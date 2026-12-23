package com.tdb.vazhipadu.offering.api.dto;

import com.tdb.vazhipadu.offering.domain.Offering;
import java.math.BigDecimal;
import java.time.Instant;

public record OfferingResponse(
        Long id,
        Long templeId,
        String name,
        BigDecimal price,
        long pricePaise,
        String currency,
        boolean active,
        Integer dailyLimit,
        Instant createdAt,
        Instant updatedAt
) {

    public static OfferingResponse from(Offering offering) {
        return new OfferingResponse(
                offering.getId(),
                offering.getTempleId(),
                offering.getName(),
                offering.getPrice().toRupees(),
                offering.getPricePaise(),
                "INR",
                offering.isActive(),
                offering.getDailyLimit(),
                offering.getCreatedAt(),
                offering.getUpdatedAt()
        );
    }
}
