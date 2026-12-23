package com.tdb.vazhipadu.order.api.dto;

import com.tdb.vazhipadu.order.domain.OrderItem;
import java.math.BigDecimal;

public record OrderItemResponse(
        Long id,
        Long offeringId,
        String offeringName,
        BigDecimal unitPrice,
        long unitPricePaise,
        int quantity,
        BigDecimal lineTotal,
        long lineTotalPaise
) {

    public static OrderItemResponse from(OrderItem item) {
        return new OrderItemResponse(
                item.getId(),
                item.getOfferingId(),
                item.getOfferingNameSnapshot(),
                item.getUnitPrice().toRupees(),
                item.getUnitPricePaise(),
                item.getQuantity(),
                item.getLineTotal().toRupees(),
                item.getLineTotalPaise()
        );
    }
}
