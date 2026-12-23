package com.tdb.vazhipadu.report;

import static org.assertj.core.api.Assertions.assertThat;

import com.tdb.vazhipadu.config.ClockConfig;
import com.tdb.vazhipadu.offering.api.dto.CreateOfferingRequest;
import com.tdb.vazhipadu.offering.api.dto.OfferingResponse;
import com.tdb.vazhipadu.offering.api.dto.UpdateOfferingRequest;
import com.tdb.vazhipadu.offering.repository.OfferingDailyQuotaRepository;
import com.tdb.vazhipadu.order.api.dto.CancelOrderRequest;
import com.tdb.vazhipadu.order.api.dto.CreateOrderRequest;
import com.tdb.vazhipadu.order.api.dto.OrderItemRequest;
import com.tdb.vazhipadu.order.api.dto.OrderResponse;
import com.tdb.vazhipadu.order.domain.OrderStatus;
import com.tdb.vazhipadu.report.api.dto.DailyCollectionReportResponse;
import com.tdb.vazhipadu.report.api.dto.OfferingCollectionResponse;
import com.tdb.vazhipadu.temple.api.dto.CreateTempleRequest;
import com.tdb.vazhipadu.temple.api.dto.TempleResponse;
import java.math.BigDecimal;
import java.sql.Timestamp;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
class CancellationAndDailyCollectionIntegrationTest {

    @Autowired
    private TestRestTemplate restTemplate;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private OfferingDailyQuotaRepository quotaRepository;

    @Autowired
    private Clock clock;

    private long templeId;
    private LocalDate serviceDate;

    @BeforeEach
    void setUp() {
        serviceDate = LocalDate.now(clock.withZone(ClockConfig.IST)).plusDays(5);
        ResponseEntity<TempleResponse> res = restTemplate.postForEntity(
                "/api/v1/temples",
                new CreateTempleRequest("RPT_" + System.nanoTime(), "Finance Report Temple", "Kerala"),
                TempleResponse.class
        );
        assertThat(res.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        assertThat(res.getBody()).isNotNull();
        templeId = res.getBody().id();
    }

    @Test
    void cancelledOrderIsExcludedFromReportAndFreesDailyLimitImmediately() {
        long poojaId = createOffering("Special Pooja", new BigDecimal("120.50"), 2);
        LocalDate reportDate = LocalDate.now(clock.withZone(ClockConfig.IST));

        // Fill daily limit of 2
        OrderResponse order = placeOrder(List.of(new OrderItemRequest(poojaId, 2)), "9876501001");
        assertThat(order.totalAmountPaise()).isEqualTo(24100L);

        // Next booking must fail due to daily limit
        ResponseEntity<Map> blocked = restTemplate.postForEntity(
                "/api/v1/temples/{templeId}/orders",
                new CreateOrderRequest("Blocked", "9876501002", "Rohini", serviceDate, List.of(new OrderItemRequest(poojaId, 1))),
                Map.class,
                templeId
        );
        assertThat(blocked.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);

        // Cancel order
        ResponseEntity<OrderResponse> cancelled = restTemplate.postForEntity(
                "/api/v1/orders/{orderId}/cancel",
                new CancelOrderRequest("Devotee requested refund at counter"),
                OrderResponse.class,
                order.id()
        );
        assertThat(cancelled.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(cancelled.getBody()).isNotNull();
        assertThat(cancelled.getBody().status()).isEqualTo(OrderStatus.CANCELLED);
        assertThat(cancelled.getBody().cancelledAt()).isNotNull();
        assertThat(cancelled.getBody().cancellationReason()).isEqualTo("Devotee requested refund at counter");

        // Report must exclude the cancelled order
        DailyCollectionReportResponse emptyReport = getReport(reportDate);
        assertThat(emptyReport.confirmedOrderCount()).isEqualTo(0);
        assertThat(emptyReport.totalAmountPaise()).isEqualTo(0);
        assertThat(emptyReport.totalAmount()).isEqualByComparingTo("0.00");
        assertThat(emptyReport.offerings()).isEmpty();

        // Daily limit of 2 is free again -> booking 2 succeeds
        OrderResponse rebooked = placeOrder(List.of(new OrderItemRequest(poojaId, 2)), "9876501003");
        assertThat(rebooked.status()).isEqualTo(OrderStatus.CONFIRMED);

        DailyCollectionReportResponse updatedReport = getReport(reportDate);
        assertThat(updatedReport.confirmedOrderCount()).isEqualTo(1);
        assertThat(updatedReport.totalAmountPaise()).isEqualTo(24100L);
        assertThat(updatedReport.totalAmount()).isEqualByComparingTo("241.00");
    }

    @Test
    void preventsDoubleCancellationAndDoubleQuotaReleaseUnderConcurrency() throws Exception {
        long poojaId = createOffering("Limited Ritual", new BigDecimal("75.00"), 5);
        OrderResponse order1 = placeOrder(List.of(new OrderItemRequest(poojaId, 2)), "9876502001");
        placeOrder(List.of(new OrderItemRequest(poojaId, 2)), "9876502002");

        int threads = 10;
        ExecutorService executor = Executors.newFixedThreadPool(threads);
        CountDownLatch ready = new CountDownLatch(threads);
        CountDownLatch start = new CountDownLatch(1);
        List<Future<Integer>> futures = new ArrayList<>();

        for (int i = 0; i < threads; i++) {
            futures.add(executor.submit(() -> {
                ready.countDown();
                start.await(5, TimeUnit.SECONDS);
                return restTemplate.postForEntity(
                        "/api/v1/orders/{orderId}/cancel",
                        new CancelOrderRequest("Duplicate click"),
                        String.class,
                        order1.id()
                ).getStatusCode().value();
            }));
        }

        assertThat(ready.await(10, TimeUnit.SECONDS)).isTrue();
        start.countDown();

        List<Integer> codes = new ArrayList<>();
        for (Future<Integer> future : futures) {
            codes.add(future.get(15, TimeUnit.SECONDS));
        }
        executor.shutdownNow();

        assertThat(codes.stream().filter(c -> c == 200).count()).isEqualTo(1);
        assertThat(codes.stream().filter(c -> c == 409).count()).isEqualTo(9);

        // Quota started at 4 (2 + 2), must decrement by exactly 2 -> remaining booked = 2
        int remainingBooked = quotaRepository.findByOfferingIdAndOfferingDate(poojaId, serviceDate)
                .orElseThrow()
                .getBookedQuantity();
        assertThat(remainingBooked).isEqualTo(2);
    }

    @Test
    void countsOrderPlacedAt0015IstOnThatIstDateAndRespectsHalfOpenIstBoundaries() {
        long pushpanjaliId = createOffering("Pushpanjali", new BigDecimal("30.00"), null);

        OrderResponse prevNightOrder = placeOrder(List.of(new OrderItemRequest(pushpanjaliId, 1)), "9876503001");
        OrderResponse earlyMorningOrder = placeOrder(List.of(new OrderItemRequest(pushpanjaliId, 2)), "9876503002");
        OrderResponse nextMidnightOrder = placeOrder(List.of(new OrderItemRequest(pushpanjaliId, 3)), "9876503003");

        // 2026-12-24 23:55:00 IST == 2026-12-24T18:25:00Z -> belongs to 2026-12-24
        setCreatedAt(prevNightOrder.id(), ZonedDateTime.of(2026, 12, 24, 23, 55, 0, 0, ClockConfig.IST).toInstant());
        // 2026-12-25 00:15:00 IST == 2026-12-24T18:45:00Z (previous UTC day!) -> MUST belong to 2026-12-25
        setCreatedAt(earlyMorningOrder.id(), ZonedDateTime.of(2026, 12, 25, 0, 15, 0, 0, ClockConfig.IST).toInstant());
        // 2026-12-26 00:00:00 IST == 2026-12-25T18:30:00Z (exact endExclusive) -> MUST belong to 2026-12-26
        setCreatedAt(nextMidnightOrder.id(), ZonedDateTime.of(2026, 12, 26, 0, 0, 0, 0, ClockConfig.IST).toInstant());

        DailyCollectionReportResponse dec24 = getReport(LocalDate.of(2026, 12, 24));
        assertThat(dec24.confirmedOrderCount()).isEqualTo(1);
        assertThat(dec24.totalAmountPaise()).isEqualTo(3000L);
        assertThat(dec24.offerings()).hasSize(1);
        assertThat(dec24.offerings().get(0).count()).isEqualTo(1);

        DailyCollectionReportResponse dec25 = getReport(LocalDate.of(2026, 12, 25));
        assertThat(dec25.timezone()).isEqualTo("Asia/Kolkata");
        assertThat(dec25.confirmedOrderCount()).isEqualTo(1);
        assertThat(dec25.totalAmountPaise()).isEqualTo(6000L);
        assertThat(dec25.totalAmount()).isEqualByComparingTo("60.00");
        assertThat(dec25.offerings()).hasSize(1);
        assertThat(dec25.offerings().get(0).count()).isEqualTo(2);

        DailyCollectionReportResponse dec26 = getReport(LocalDate.of(2026, 12, 26));
        assertThat(dec26.confirmedOrderCount()).isEqualTo(1);
        assertThat(dec26.totalAmountPaise()).isEqualTo(9000L);
        assertThat(dec26.offerings().get(0).count()).isEqualTo(3);
    }

    @Test
    void matchesTotalsToExactPaisaAndReportTotalEqualsSumOfOfferingTotals() {
        long itemA = createOffering("Vazhipadu A", new BigDecimal("33.33"), null);
        long itemB = createOffering("Vazhipadu B", new BigDecimal("12.55"), null);
        long itemC = createOffering("Vazhipadu C", new BigDecimal("0.07"), null);

        LocalDate targetIstDate = LocalDate.of(2026, 11, 15);
        Instant insideIstDay = ZonedDateTime.of(2026, 11, 15, 10, 30, 0, 0, ClockConfig.IST).toInstant();

        // Order 1: 3 * 33.33 (99.99) + 2 * 12.55 (25.10) = 125.09
        OrderResponse o1 = placeOrder(
                List.of(new OrderItemRequest(itemA, 3), new OrderItemRequest(itemB, 2)),
                "9876504001"
        );
        setCreatedAt(o1.id(), insideIstDay);

        // Revise itemA price to 99.99 after booking — historical finance report must preserve 33.33 snapshot!
        restTemplate.exchange(
                "/api/v1/temples/{templeId}/offerings/{offeringId}",
                HttpMethod.PATCH,
                new HttpEntity<>(new UpdateOfferingRequest(null, new BigDecimal("99.99"), null, null, null)),
                OfferingResponse.class,
                templeId,
                itemA
        );

        // Order 2: 3 * 0.07 (0.21) + 1 * 12.55 (12.55) = 12.76
        OrderResponse o2 = placeOrder(
                List.of(new OrderItemRequest(itemC, 3), new OrderItemRequest(itemB, 1)),
                "9876504002"
        );
        setCreatedAt(o2.id(), insideIstDay.plusSeconds(60));

        // Order 3: cancelled — must not be counted
        OrderResponse o3 = placeOrder(List.of(new OrderItemRequest(itemA, 1)), "9876504003");
        setCreatedAt(o3.id(), insideIstDay.plusSeconds(120));
        restTemplate.postForEntity("/api/v1/orders/{orderId}/cancel", null, OrderResponse.class, o3.id());

        DailyCollectionReportResponse report = getReport(targetIstDate);

        // Expected: itemA = 9999 paise (qty 3), itemB = 3765 paise (qty 3), itemC = 21 paise (qty 3) -> total = 13785 paise (137.85)
        assertThat(report.confirmedOrderCount()).isEqualTo(2);
        assertThat(report.totalAmountPaise()).isEqualTo(13785L);
        assertThat(report.totalAmount()).isEqualByComparingTo("137.85");
        assertThat(report.offerings()).hasSize(3);

        long sumOfOfferingsPaise = report.offerings().stream()
                .mapToLong(OfferingCollectionResponse::totalAmountPaise)
                .sum();
        BigDecimal sumOfOfferingsRupees = report.offerings().stream()
                .map(OfferingCollectionResponse::totalAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        assertThat(report.totalAmountPaise()).isEqualTo(sumOfOfferingsPaise);
        assertThat(report.totalAmount()).isEqualByComparingTo(sumOfOfferingsRupees);
    }

    @Test
    void rejectsMissingDateParameterOnDailyCollectionReport() {
        ResponseEntity<Map> res = restTemplate.getForEntity(
                "/api/v1/temples/{templeId}/reports/daily-collection",
                Map.class,
                templeId
        );
        assertThat(res.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(res.getBody()).isNotNull();
        assertThat(res.getBody().get("code")).isEqualTo("MISSING_PARAMETER");
    }

    private long createOffering(String name, BigDecimal price, Integer dailyLimit) {
        ResponseEntity<OfferingResponse> res = restTemplate.postForEntity(
                "/api/v1/temples/{templeId}/offerings",
                new CreateOfferingRequest(name, price, true, dailyLimit),
                OfferingResponse.class,
                templeId
        );
        assertThat(res.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        assertThat(res.getBody()).isNotNull();
        return res.getBody().id();
    }

    private OrderResponse placeOrder(List<OrderItemRequest> items, String phone) {
        ResponseEntity<OrderResponse> res = restTemplate.postForEntity(
                "/api/v1/temples/{templeId}/orders",
                new CreateOrderRequest("Devotee", phone, "Rohini", serviceDate, items),
                OrderResponse.class,
                templeId
        );
        assertThat(res.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        assertThat(res.getBody()).isNotNull();
        return res.getBody();
    }

    private DailyCollectionReportResponse getReport(LocalDate date) {
        ResponseEntity<DailyCollectionReportResponse> res = restTemplate.getForEntity(
                "/api/v1/temples/{templeId}/reports/daily-collection?date={date}",
                DailyCollectionReportResponse.class,
                templeId,
                date.toString()
        );
        assertThat(res.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(res.getBody()).isNotNull();
        return res.getBody();
    }

    private void setCreatedAt(long orderId, Instant createdAt) {
        jdbcTemplate.update("UPDATE orders SET created_at = ? WHERE id = ?", Timestamp.from(createdAt), orderId);
    }
}
