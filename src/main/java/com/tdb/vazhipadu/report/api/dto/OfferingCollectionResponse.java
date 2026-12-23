package com.tdb.vazhipadu.report.api.dto;

import java.math.BigDecimal;

public record OfferingCollectionResponse(
        Long offeringId,
        String offeringName,
        long count,
        BigDecimal totalAmount,
        long totalAmountPaise
) {
}
