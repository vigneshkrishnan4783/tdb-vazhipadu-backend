package com.tdb.vazhipadu.report.api.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

public record DailyCollectionReportResponse(
        Long templeId,
        String templeName,
        LocalDate date,
        String timezone,
        Instant windowStartUtc,
        Instant windowEndUtc,
        String currency,
        long confirmedOrderCount,
        BigDecimal totalAmount,
        long totalAmountPaise,
        List<OfferingCollectionResponse> offerings
) {
}
