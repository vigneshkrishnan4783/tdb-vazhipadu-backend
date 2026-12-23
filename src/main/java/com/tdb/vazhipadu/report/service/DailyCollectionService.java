package com.tdb.vazhipadu.report.service;

import com.tdb.vazhipadu.common.domain.Money;
import com.tdb.vazhipadu.config.ClockConfig;
import com.tdb.vazhipadu.order.domain.OrderStatus;
import com.tdb.vazhipadu.order.repository.OrderItemRepository;
import com.tdb.vazhipadu.order.repository.OrderItemRepository.OfferingCollectionRow;
import com.tdb.vazhipadu.order.repository.OrderRepository;
import com.tdb.vazhipadu.report.api.dto.DailyCollectionReportResponse;
import com.tdb.vazhipadu.report.api.dto.OfferingCollectionResponse;
import com.tdb.vazhipadu.temple.domain.Temple;
import com.tdb.vazhipadu.temple.service.TempleService;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

@Service
public class DailyCollectionService {

    private final TempleService templeService;
    private final OrderRepository orderRepository;
    private final OrderItemRepository orderItemRepository;

    public DailyCollectionService(
            TempleService templeService,
            OrderRepository orderRepository,
            OrderItemRepository orderItemRepository
    ) {
        this.templeService = templeService;
        this.orderRepository = orderRepository;
        this.orderItemRepository = orderItemRepository;
    }

    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public DailyCollectionReportResponse getDailyCollection(Long templeId, LocalDate istDate) {
        Temple temple = templeService.requireTemple(templeId);

        // Evaluate the exact half-open IST calendar day [00:00:00+05:30, next day 00:00:00+05:30) in UTC
        // so the query remains SARGable on (temple_id, status, created_at) and handles midnight IST accurately.
        Instant startInclusive = istDate.atStartOfDay(ClockConfig.IST).toInstant();
        Instant endExclusive = istDate.plusDays(1).atStartOfDay(ClockConfig.IST).toInstant();

        List<OfferingCollectionRow> rows = orderItemRepository.aggregateCollectionByOffering(
                templeId,
                OrderStatus.CONFIRMED,
                startInclusive,
                endExclusive
        );

        long confirmedOrderCount = orderRepository.countByTempleAndStatusInCreatedWindow(
                templeId,
                OrderStatus.CONFIRMED,
                startInclusive,
                endExclusive
        );

        long expectedOrderTotalPaise = orderRepository.sumTotalPaiseByTempleAndStatusInCreatedWindow(
                templeId,
                OrderStatus.CONFIRMED,
                startInclusive,
                endExclusive
        );

        Money grandTotal = Money.ZERO;
        List<OfferingCollectionResponse> offeringLines = new java.util.ArrayList<>(rows.size());
        for (OfferingCollectionRow row : rows) {
            Money lineTotal = Money.ofPaise(row.getTotalAmountPaise());
            grandTotal = grandTotal.plus(lineTotal);
            offeringLines.add(new OfferingCollectionResponse(
                    row.getOfferingId(),
                    row.getOfferingName(),
                    row.getTotalCount(),
                    lineTotal.toRupees(),
                    lineTotal.paise()
            ));
        }

        if (grandTotal.paise() != expectedOrderTotalPaise) {
            throw new IllegalStateException(
                    "Daily collection reconciliation mismatch for temple " + templeId + " on " + istDate
                            + ": sum of offering lines (" + grandTotal.paise()
                            + " paise) != sum of confirmed orders (" + expectedOrderTotalPaise + " paise)"
            );
        }

        return new DailyCollectionReportResponse(
                temple.getId(),
                temple.getName(),
                istDate,
                ClockConfig.IST.getId(),
                startInclusive,
                endExclusive,
                "INR",
                confirmedOrderCount,
                grandTotal.toRupees(),
                grandTotal.paise(),
                List.copyOf(offeringLines)
        );
    }
}
