package com.tdb.vazhipadu.order;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.tdb.vazhipadu.config.ClockConfig;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class OrderSearchIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private Clock clock;

    private long templeId;
    private long offeringId;
    private LocalDate dateOne;
    private LocalDate dateTwo;

    @BeforeEach
    void setUp() throws Exception {
        LocalDate todayIst = LocalDate.now(clock.withZone(ClockConfig.IST));
        dateOne = todayIst.plusDays(1);
        dateTwo = todayIst.plusDays(2);

        templeId = createTemple("SRCH_" + System.nanoTime(), "Search Test Temple");
        offeringId = createOffering(templeId, "Pushpanjali", "30.00");
    }

    @Test
    void searchesByDevoteePhoneAndFiltersByDateAndStatus() throws Exception {
        long otherTempleId = createTemple("OTH_" + System.nanoTime(), "Other Temple");
        long otherOfferingId = createOffering(otherTempleId, "Archana", "50.00");

        long targetOrder1 = placeOrder(templeId, offeringId, "Devotee A", "+91 98765-11111", dateOne);
        long targetOrder2 = placeOrder(templeId, offeringId, "Devotee A", "919876511111", dateTwo);
        placeOrder(templeId, offeringId, "Devotee B", "+91 98765-22222", dateOne);
        // Same phone in another temple must not leak into this temple's search results
        placeOrder(otherTempleId, otherOfferingId, "Devotee A", "+91 98765-11111", dateOne);

        // Search by phone (with formatting spaces/hyphens) returns only that devotee's orders for this temple
        MvcResult phoneSearch = mockMvc.perform(get("/api/v1/temples/{templeId}/orders", templeId)
                        .param("phone", "+91 98765 11111"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.items[0].id").value(targetOrder1))
                .andExpect(jsonPath("$.items[0].items.length()").value(1))
                .andReturn();
        assertThat(objectMapper.readTree(phoneSearch.getResponse().getContentAsString()).get("items").size()).isEqualTo(1);

        // Filter by date + status returns matching confirmed orders only
        mockMvc.perform(get("/api/v1/temples/{templeId}/orders", templeId)
                        .param("date", dateTwo.toString())
                        .param("status", "CONFIRMED"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.items[0].id").value(targetOrder2));

        // Filter by CANCELLED when none cancelled returns empty page
        mockMvc.perform(get("/api/v1/temples/{templeId}/orders", templeId)
                        .param("status", "CANCELLED"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(0))
                .andExpect(jsonPath("$.items.length()").value(0));
    }

    @Test
    void paginatesInStableOrderWithNoRepeatsOrGapsAcrossOffsetAndCursorModes() throws Exception {
        List<Long> createdIds = new ArrayList<>();
        for (int i = 0; i < 7; i++) {
            createdIds.add(placeOrder(templeId, offeringId, "Devotee " + i, "987650000" + i, dateOne));
        }

        // Force identical created_at timestamps on the middle 4 orders to prove deterministic id tie-breaking
        Instant sharedTimestamp = Instant.parse("2026-12-23T06:30:00Z");
        for (int i = 1; i <= 4; i++) {
            jdbcTemplate.update(
                    "UPDATE orders SET created_at = ? WHERE id = ?",
                    java.sql.Timestamp.from(sharedTimestamp),
                    createdIds.get(i)
            );
        }

        // Traverse all 3 offset pages (size=3 -> 3, 3, 1)
        List<Long> offsetCollected = new ArrayList<>();
        for (int page = 0; page < 3; page++) {
            MvcResult res = mockMvc.perform(get("/api/v1/temples/{templeId}/orders", templeId)
                            .param("page", String.valueOf(page))
                            .param("size", "3"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.page").value(page))
                    .andExpect(jsonPath("$.totalElements").value(7))
                    .andExpect(jsonPath("$.totalPages").value(3))
                    .andReturn();

            JsonNode body = objectMapper.readTree(res.getResponse().getContentAsString());
            for (JsonNode item : body.get("items")) {
                offsetCollected.add(item.get("id").asLong());
            }
        }

        assertThat(offsetCollected).hasSize(7);
        assertThat(new HashSet<>(offsetCollected)).containsExactlyInAnyOrderElementsOf(createdIds);

        // Traverse all pages via keyset cursor and verify exact identical ordering with zero repeats/gaps
        List<Long> cursorCollected = new ArrayList<>();
        String cursor = null;
        int pagesVisited = 0;
        do {
            var requestBuilder = get("/api/v1/temples/{templeId}/orders", templeId).param("size", "3");
            if (cursor != null) {
                requestBuilder.param("cursor", cursor);
            }
            MvcResult res = mockMvc.perform(requestBuilder)
                    .andExpect(status().isOk())
                    .andReturn();
            JsonNode body = objectMapper.readTree(res.getResponse().getContentAsString());
            for (JsonNode item : body.get("items")) {
                cursorCollected.add(item.get("id").asLong());
            }
            cursor = body.hasNonNull("nextCursor") ? body.get("nextCursor").asText() : null;
            pagesVisited++;
        } while (cursor != null);

        assertThat(pagesVisited).isEqualTo(3);
        assertThat(cursorCollected).containsExactlyElementsOf(offsetCollected);
    }

    @Test
    void verifiesCompositeSearchIndexesExistAndPhoneQueryUsesIndex() throws Exception {
        placeOrder(templeId, offeringId, "Indexed Devotee", "9999988888", dateOne);

        List<String> indexNames = jdbcTemplate.queryForList(
                "SELECT LOWER(INDEX_NAME) FROM INFORMATION_SCHEMA.INDEXES WHERE LOWER(TABLE_NAME) = 'orders'",
                String.class
        );
        Set<String> uniqueIndexes = new HashSet<>(indexNames);
        assertThat(uniqueIndexes).contains(
                "idx_orders_temple_date_status_sort",
                "idx_orders_temple_status_sort",
                "idx_orders_temple_phone_sort",
                "idx_orders_temple_sort"
        );

        String explainPlan = jdbcTemplate.queryForObject(
                "EXPLAIN SELECT id FROM orders WHERE temple_id = ? AND devotee_phone = ? ORDER BY created_at DESC, id DESC",
                String.class,
                templeId,
                "9999988888"
        );
        assertThat(explainPlan).isNotNull();
        assertThat(explainPlan.toLowerCase()).contains("idx_orders_temple_phone_sort");
    }

    @Test
    void rejectsInvalidPaginationParametersWithConsistentErrorEnvelope() throws Exception {
        mockMvc.perform(get("/api/v1/temples/{templeId}/orders", templeId).param("page", "-1"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_INPUT"));

        mockMvc.perform(get("/api/v1/temples/{templeId}/orders", templeId).param("size", "500"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_INPUT"));

        mockMvc.perform(get("/api/v1/temples/{templeId}/orders", templeId).param("cursor", "invalid!!!"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_INPUT"));

        mockMvc.perform(get("/api/v1/temples/{templeId}/orders", templeId)
                        .param("page", "2")
                        .param("cursor", "MTcwMDAwMDAwMDowOjE"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_INPUT"));
    }

    private long createTemple(String code, String name) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/v1/temples")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"code": "%s", "name": "%s"}
                                """.formatted(code, name)))
                .andExpect(status().isCreated())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString()).get("id").asLong();
    }

    private long createOffering(long targetTempleId, String name, String price) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/v1/temples/{templeId}/offerings", targetTempleId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name": "%s", "price": %s, "active": true}
                                """.formatted(name, price)))
                .andExpect(status().isCreated())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString()).get("id").asLong();
    }

    private long placeOrder(
            long targetTempleId,
            long targetOfferingId,
            String devoteeName,
            String devoteePhone,
            LocalDate offeringDate
    ) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/v1/temples/{templeId}/orders", targetTempleId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "devoteeName": "%s",
                                  "devoteePhone": "%s",
                                  "birthStar": "Rohini",
                                  "offeringDate": "%s",
                                  "items": [{"offeringId": %d, "quantity": 1}]
                                }
                                """.formatted(devoteeName, devoteePhone, offeringDate, targetOfferingId)))
                .andExpect(status().isCreated())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString()).get("id").asLong();
    }
}
