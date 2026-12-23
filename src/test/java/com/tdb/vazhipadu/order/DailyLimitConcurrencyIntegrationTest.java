package com.tdb.vazhipadu.order;

import static org.assertj.core.api.Assertions.assertThat;

import com.tdb.vazhipadu.config.ClockConfig;
import com.tdb.vazhipadu.offering.api.dto.CreateOfferingRequest;
import com.tdb.vazhipadu.offering.api.dto.OfferingResponse;
import com.tdb.vazhipadu.offering.api.dto.UpdateOfferingRequest;
import com.tdb.vazhipadu.offering.domain.OfferingDailyQuota;
import com.tdb.vazhipadu.offering.repository.OfferingDailyQuotaRepository;
import com.tdb.vazhipadu.order.api.dto.CreateOrderRequest;
import com.tdb.vazhipadu.order.api.dto.OrderItemRequest;
import com.tdb.vazhipadu.order.api.dto.OrderResponse;
import com.tdb.vazhipadu.temple.api.dto.CreateTempleRequest;
import com.tdb.vazhipadu.temple.api.dto.TempleResponse;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Callable;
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
import org.springframework.test.context.ActiveProfiles;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
class DailyLimitConcurrencyIntegrationTest {

    @Autowired
    private TestRestTemplate restTemplate;

    @Autowired
    private OfferingDailyQuotaRepository quotaRepository;

    @Autowired
    private Clock clock;

    private long templeId;
    private LocalDate serviceDate;
    private LocalDate nextDay;

    @BeforeEach
    void setUp() {
        LocalDate todayIst = LocalDate.now(clock.withZone(ClockConfig.IST));
        serviceDate = todayIst.plusDays(3);
        nextDay = todayIst.plusDays(4);

        ResponseEntity<TempleResponse> response = restTemplate.postForEntity(
                "/api/v1/temples",
                new CreateTempleRequest("LIM_" + System.nanoTime(), "Limit Test Temple", "Kerala"),
                TempleResponse.class
        );
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        assertThat(response.getBody()).isNotNull();
        templeId = response.getBody().id();
    }

    @Test
    void rejectsOrderExceedingRemainingDailyLimitAndAllowsExactFit() {
        long offeringId = createOffering("Udayasthamana Pooja", new BigDecimal("500.00"), 5);

        // Book 4 units first
        ResponseEntity<OrderResponse> initial = placeOrder(offeringId, 4, serviceDate, "9876543210");
        assertThat(initial.getStatusCode()).isEqualTo(HttpStatus.CREATED);

        // Order for 2 must be rejected (4 + 2 > 5)
        ResponseEntity<Map> overLimit = restTemplate.postForEntity(
                "/api/v1/temples/{templeId}/orders",
                new CreateOrderRequest(
                        "Devotee Over",
                        "9876543211",
                        "Rohini",
                        serviceDate,
                        List.of(new OrderItemRequest(offeringId, 2))
                ),
                Map.class,
                templeId
        );
        assertThat(overLimit.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(overLimit.getBody()).isNotNull();
        assertThat(overLimit.getBody().get("code")).isEqualTo("DAILY_LIMIT_EXCEEDED");

        // Order for 1 must succeed (4 + 1 == 5)
        ResponseEntity<OrderResponse> exactFit = placeOrder(offeringId, 1, serviceDate, "9876543212");
        assertThat(exactFit.getStatusCode()).isEqualTo(HttpStatus.CREATED);

        // Different date still has full quota of 5
        ResponseEntity<OrderResponse> nextDayOrder = placeOrder(offeringId, 5, nextDay, "9876543213");
        assertThat(nextDayOrder.getStatusCode()).isEqualTo(HttpStatus.CREATED);
    }

    @Test
    void enforcesDailyLimitOfFiveAcrossTwentySimultaneousRequests() throws Exception {
        long offeringId = createOffering("Concurrent Special Pooja", new BigDecimal("250.00"), 5);

        int totalThreads = 20;
        ExecutorService executor = Executors.newFixedThreadPool(totalThreads);
        CountDownLatch readyLatch = new CountDownLatch(totalThreads);
        CountDownLatch startGate = new CountDownLatch(1);

        List<Future<Integer>> futures = new ArrayList<>();
        for (int i = 0; i < totalThreads; i++) {
            final int idx = i;
            Callable<Integer> task = () -> {
                readyLatch.countDown();
                startGate.await(5, TimeUnit.SECONDS);
                ResponseEntity<String> res = restTemplate.postForEntity(
                        "/api/v1/temples/{templeId}/orders",
                        new CreateOrderRequest(
                                "Devotee " + idx,
                                String.format("9876500%03d", idx),
                                "Thiruvonam",
                                serviceDate,
                                List.of(new OrderItemRequest(offeringId, 1))
                        ),
                        String.class,
                        templeId
                );
                return res.getStatusCode().value();
            };
            futures.add(executor.submit(task));
        }

        assertThat(readyLatch.await(10, TimeUnit.SECONDS)).isTrue();
        startGate.countDown();

        List<Integer> statusCodes = new ArrayList<>();
        for (Future<Integer> future : futures) {
            statusCodes.add(future.get(15, TimeUnit.SECONDS));
        }
        executor.shutdownNow();

        long succeeded = statusCodes.stream().filter(code -> code == 201).count();
        long rejectedByLimit = statusCodes.stream().filter(code -> code == 409).count();

        assertThat(succeeded).isEqualTo(5);
        assertThat(rejectedByLimit).isEqualTo(15);

        OfferingDailyQuota quota = quotaRepository.findByOfferingIdAndOfferingDate(offeringId, serviceDate).orElseThrow();
        assertThat(quota.getBookedQuantity()).isEqualTo(5);
    }

    @Test
    void rollsBackAllQuotasAtomicallyWhenSecondItemExceedsDailyLimit() {
        long offeringA = createOffering("Offering A", new BigDecimal("100.00"), 5);
        long offeringB = createOffering("Offering B", new BigDecimal("200.00"), 1);

        // Request 2 of A (valid) + 2 of B (exceeds limit 1) -> entire transaction must roll back
        ResponseEntity<Map> failed = restTemplate.postForEntity(
                "/api/v1/temples/{templeId}/orders",
                new CreateOrderRequest(
                        "Atomic Devotee",
                        "9876543220",
                        "Ashwini",
                        serviceDate,
                        List.of(new OrderItemRequest(offeringA, 2), new OrderItemRequest(offeringB, 2))
                ),
                Map.class,
                templeId
        );
        assertThat(failed.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);

        // Full quota of 5 must still be available for Offering A
        ResponseEntity<OrderResponse> fullBookingA = placeOrder(offeringA, 5, serviceDate, "9876543221");
        assertThat(fullBookingA.getStatusCode()).isEqualTo(HttpStatus.CREATED);
    }

    @Test
    void avoidsDeadlocksWhenConcurrentMultiItemOrdersArriveInOppositeOrders() throws Exception {
        long offeringA = createOffering("Combo A", new BigDecimal("50.00"), 10);
        long offeringB = createOffering("Combo B", new BigDecimal("75.00"), 10);

        int threads = 10;
        ExecutorService executor = Executors.newFixedThreadPool(threads);
        CountDownLatch readyLatch = new CountDownLatch(threads);
        CountDownLatch startGate = new CountDownLatch(1);

        List<Future<Integer>> futures = new ArrayList<>();
        for (int i = 0; i < threads; i++) {
            final int idx = i;
            List<OrderItemRequest> items = (idx % 2 == 0)
                    ? List.of(new OrderItemRequest(offeringA, 1), new OrderItemRequest(offeringB, 1))
                    : List.of(new OrderItemRequest(offeringB, 1), new OrderItemRequest(offeringA, 1));
            futures.add(executor.submit(() -> {
                readyLatch.countDown();
                startGate.await(5, TimeUnit.SECONDS);
                return restTemplate.postForEntity(
                        "/api/v1/temples/{templeId}/orders",
                        new CreateOrderRequest("Combo Devotee " + idx, "987651100" + idx, "Pooyam", serviceDate, items),
                        String.class,
                        templeId
                ).getStatusCode().value();
            }));
        }

        assertThat(readyLatch.await(10, TimeUnit.SECONDS)).isTrue();
        startGate.countDown();

        List<Integer> codes = new ArrayList<>();
        for (Future<Integer> future : futures) {
            codes.add(future.get(15, TimeUnit.SECONDS));
        }
        executor.shutdownNow();

        assertThat(codes).allMatch(code -> code == 201);
        assertThat(quotaRepository.findByOfferingIdAndOfferingDate(offeringA, serviceDate).orElseThrow().getBookedQuantity())
                .isEqualTo(10);
        assertThat(quotaRepository.findByOfferingIdAndOfferingDate(offeringB, serviceDate).orElseThrow().getBookedQuantity())
                .isEqualTo(10);
    }

    @Test
    void supportsSettingAndClearingDailyLimitViaPatch() {
        long offeringId = createOffering("Flexible Pooja", new BigDecimal("40.00"), null);

        // Unlimited accepts 50
        assertThat(placeOrder(offeringId, 50, serviceDate, "9876599999").getStatusCode())
                .isEqualTo(HttpStatus.CREATED);

        // Set daily limit to 50 -> further booking for 1 on same date rejected because prior bookings were tracked
        ResponseEntity<OfferingResponse> patched = restTemplate.exchange(
                "/api/v1/temples/{templeId}/offerings/{offeringId}",
                HttpMethod.PATCH,
                new HttpEntity<>(new UpdateOfferingRequest(null, null, null, 50, null)),
                OfferingResponse.class,
                templeId,
                offeringId
        );
        assertThat(patched.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(patched.getBody()).isNotNull();
        assertThat(patched.getBody().dailyLimit()).isEqualTo(50);

        ResponseEntity<Map> blocked = restTemplate.postForEntity(
                "/api/v1/temples/{templeId}/orders",
                new CreateOrderRequest("Blocked", "9876599998", "Rohini", serviceDate, List.of(new OrderItemRequest(offeringId, 1))),
                Map.class,
                templeId
        );
        assertThat(blocked.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);

        // Clear daily limit -> becomes unlimited again
        ResponseEntity<OfferingResponse> cleared = restTemplate.exchange(
                "/api/v1/temples/{templeId}/offerings/{offeringId}",
                HttpMethod.PATCH,
                new HttpEntity<>(new UpdateOfferingRequest(null, null, null, null, true)),
                OfferingResponse.class,
                templeId,
                offeringId
        );
        assertThat(cleared.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(cleared.getBody()).isNotNull();
        assertThat(cleared.getBody().dailyLimit()).isNull();

        assertThat(placeOrder(offeringId, 5, serviceDate, "9876599997").getStatusCode())
                .isEqualTo(HttpStatus.CREATED);

        // Conflicting dailyLimit + clearDailyLimit=true rejected cleanly
        ResponseEntity<Map> conflictingPatch = restTemplate.exchange(
                "/api/v1/temples/{templeId}/offerings/{offeringId}",
                HttpMethod.PATCH,
                new HttpEntity<>(new UpdateOfferingRequest(null, null, null, 10, true)),
                Map.class,
                templeId,
                offeringId
        );
        assertThat(conflictingPatch.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(conflictingPatch.getBody()).isNotNull();
        assertThat(conflictingPatch.getBody().get("code")).isEqualTo("INVALID_INPUT");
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

    private ResponseEntity<OrderResponse> placeOrder(long offeringId, int qty, LocalDate date, String phone) {
        return restTemplate.postForEntity(
                "/api/v1/temples/{templeId}/orders",
                new CreateOrderRequest(
                        "Test Devotee",
                        phone,
                        "Rohini",
                        date,
                        List.of(new OrderItemRequest(offeringId, qty))
                ),
                OrderResponse.class,
                templeId
        );
    }
}
