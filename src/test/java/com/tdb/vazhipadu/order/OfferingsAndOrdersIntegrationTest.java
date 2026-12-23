package com.tdb.vazhipadu.order;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.tdb.vazhipadu.config.ClockConfig;
import java.time.Clock;
import java.time.LocalDate;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class OfferingsAndOrdersIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private Clock clock;

    private long templeId;
    private LocalDate tomorrowIst;

    @BeforeEach
    void setUp() throws Exception {
        tomorrowIst = LocalDate.now(clock.withZone(ClockConfig.IST)).plusDays(1);
        String uniqueCode = "SBR_" + System.nanoTime();
        MvcResult templeResult = mockMvc.perform(post("/api/v1/temples")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "code": "%s",
                                  "name": "Sabarimala Sree Dharma Sastha Temple",
                                  "location": "Pathanamthitta, Kerala"
                                }
                                """.formatted(uniqueCode)))
                .andExpect(status().isCreated())
                .andReturn();
        templeId = objectMapper.readTree(templeResult.getResponse().getContentAsString()).get("id").asLong();
    }

    @Test
    void calculatesOrderTotalOnServerForTwoPushpanjaliAndOneArchanaAndRetrievesById() throws Exception {
        long pushpanjaliId = createOffering(templeId, "Pushpanjali", "30.00", true);
        long archanaId = createOffering(templeId, "Archana", "50.00", true);

        MvcResult createResult = mockMvc.perform(post("/api/v1/temples/{templeId}/orders", templeId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "devoteeName": "Arjun Nair",
                                  "devoteePhone": "+91 98765-43210",
                                  "birthStar": "Rohini",
                                  "offeringDate": "%s",
                                  "items": [
                                    {"offeringId": %d, "quantity": 2},
                                    {"offeringId": %d, "quantity": 1}
                                  ]
                                }
                                """.formatted(tomorrowIst, pushpanjaliId, archanaId)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.templeId").value(templeId))
                .andExpect(jsonPath("$.status").value("CONFIRMED"))
                .andExpect(jsonPath("$.devoteeName").value("Arjun Nair"))
                .andExpect(jsonPath("$.devoteePhone").value("+919876543210"))
                .andExpect(jsonPath("$.birthStar").value("Rohini"))
                .andExpect(jsonPath("$.totalAmount").value(110.00))
                .andExpect(jsonPath("$.totalAmountPaise").value(11000))
                .andExpect(jsonPath("$.currency").value("INR"))
                .andExpect(jsonPath("$.items.length()").value(2))
                .andExpect(jsonPath("$.items[0].lineTotal").value(60.00))
                .andExpect(jsonPath("$.items[1].lineTotal").value(50.00))
                .andReturn();

        long orderId = objectMapper.readTree(createResult.getResponse().getContentAsString()).get("id").asLong();

        // Update Pushpanjali price to Rs 45 afterwards — historical order must remain immutable at Rs 110
        mockMvc.perform(patch("/api/v1/temples/{templeId}/offerings/{offeringId}", templeId, pushpanjaliId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"price": 45.00}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.price").value(45.00));

        mockMvc.perform(get("/api/v1/orders/{orderId}", orderId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(orderId))
                .andExpect(jsonPath("$.totalAmount").value(110.00))
                .andExpect(jsonPath("$.totalAmountPaise").value(11000))
                .andExpect(jsonPath("$.items[0].unitPrice").value(30.00));
    }

    @Test
    void rejectsOrderForInactiveOfferingWithConsistentErrorFormat() throws Exception {
        long inactiveOfferingId = createOffering(templeId, "Udayasthamana Pooja", "1500.00", false);

        mockMvc.perform(post("/api/v1/temples/{templeId}/orders", templeId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "devoteeName": "Meera Krishnan",
                                  "devoteePhone": "9876543210",
                                  "birthStar": "Thiruvonam",
                                  "offeringDate": "%s",
                                  "items": [
                                    {"offeringId": %d, "quantity": 1}
                                  ]
                                }
                                """.formatted(tomorrowIst, inactiveOfferingId)))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.status").value(422))
                .andExpect(jsonPath("$.code").value("OFFERING_INACTIVE"))
                .andExpect(jsonPath("$.path").value("/api/v1/temples/" + templeId + "/orders"))
                .andExpect(jsonPath("$.timestamp").exists());
    }

    @Test
    void rejectsCrossTempleOfferingAndDuplicateOfferingItems() throws Exception {
        String otherCode = "GVR_" + System.nanoTime();
        MvcResult otherTempleRes = mockMvc.perform(post("/api/v1/temples")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"code": "%s", "name": "Other Temple"}
                                """.formatted(otherCode)))
                .andExpect(status().isCreated())
                .andReturn();
        long otherTempleId = objectMapper.readTree(otherTempleRes.getResponse().getContentAsString()).get("id").asLong();
        long otherTempleOfferingId = createOffering(otherTempleId, "Neyvilakku", "100.00", true);
        long localOfferingId = createOffering(templeId, "Ganapathi Homam", "250.00", true);

        // Cross-temple offering rejected
        mockMvc.perform(post("/api/v1/temples/{templeId}/orders", templeId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "devoteeName": "Devotee One",
                                  "devoteePhone": "9876543210",
                                  "birthStar": "Ashwini",
                                  "offeringDate": "%s",
                                  "items": [{"offeringId": %d, "quantity": 1}]
                                }
                                """.formatted(tomorrowIst, otherTempleOfferingId)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("OFFERING_NOT_FOUND"));

        // Duplicate offeringId in same order rejected
        mockMvc.perform(post("/api/v1/temples/{templeId}/orders", templeId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "devoteeName": "Devotee One",
                                  "devoteePhone": "9876543210",
                                  "birthStar": "Ashwini",
                                  "offeringDate": "%s",
                                  "items": [
                                    {"offeringId": %d, "quantity": 1},
                                    {"offeringId": %d, "quantity": 2}
                                  ]
                                }
                                """.formatted(tomorrowIst, localOfferingId, localOfferingId)))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("DUPLICATE_OFFERING_IN_ORDER"));
    }

    @Test
    void rejectsInvalidInputsWithConsistentJsonErrorContract() throws Exception {
        long offeringId = createOffering(templeId, "Appam", "60.00", true);

        // Duplicate offering name (case-insensitive)
        mockMvc.perform(post("/api/v1/temples/{templeId}/offerings", templeId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name": "  appam ", "price": 60.00}
                                """))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("OFFERING_ALREADY_EXISTS"));

        // Sub-paisa precision rejected
        mockMvc.perform(post("/api/v1/temples/{templeId}/offerings", templeId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name": "Aravana", "price": 100.005}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.fieldErrors[0].field").value("price"));

        // Past offering date rejected
        LocalDate yesterdayIst = LocalDate.now(clock.withZone(ClockConfig.IST)).minusDays(1);
        mockMvc.perform(post("/api/v1/temples/{templeId}/orders", templeId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "devoteeName": "Suresh Menon",
                                  "devoteePhone": "9876543210",
                                  "birthStar": "Pooyam",
                                  "offeringDate": "%s",
                                  "items": [{"offeringId": %d, "quantity": 1}]
                                }
                                """.formatted(yesterdayIst, offeringId)))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("PAST_OFFERING_DATE"));

        // Missing fields / invalid quantity returns fieldErrors
        mockMvc.perform(post("/api/v1/temples/{templeId}/orders", templeId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "devoteeName": "",
                                  "devoteePhone": "9876543210",
                                  "birthStar": "Pooyam",
                                  "offeringDate": "%s",
                                  "items": [{"offeringId": %d, "quantity": 0}]
                                }
                                """.formatted(tomorrowIst, offeringId)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.fieldErrors.length()").value(2));

        // Unknown order returns 404
        mockMvc.perform(get("/api/v1/orders/9999999"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("ORDER_NOT_FOUND"));
    }

    @Test
    void listsOfferingsWithOptionalActiveOnlyFilter() throws Exception {
        createOffering(templeId, "Active Pooja", "25.00", true);
        createOffering(templeId, "Seasonal Pooja", "500.00", false);

        MvcResult allRes = mockMvc.perform(get("/api/v1/temples/{templeId}/offerings", templeId))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode allJson = objectMapper.readTree(allRes.getResponse().getContentAsString());
        assertThat(allJson.size()).isEqualTo(2);

        MvcResult activeRes = mockMvc.perform(get("/api/v1/temples/{templeId}/offerings", templeId)
                        .param("activeOnly", "true"))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode activeJson = objectMapper.readTree(activeRes.getResponse().getContentAsString());
        assertThat(activeJson.size()).isEqualTo(1);
        assertThat(activeJson.get(0).get("name").asText()).isEqualTo("Active Pooja");
    }

    private long createOffering(long targetTempleId, String name, String price, boolean active) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/v1/temples/{templeId}/offerings", targetTempleId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "%s",
                                  "price": %s,
                                  "active": %s
                                }
                                """.formatted(name, price, active)))
                .andExpect(status().isCreated())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString()).get("id").asLong();
    }
}
