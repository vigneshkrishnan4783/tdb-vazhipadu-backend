package com.tdb.vazhipadu.order.api.dto;

import com.tdb.vazhipadu.order.domain.OrderStatus;
import com.tdb.vazhipadu.order.domain.VazhipaduOrder;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

public record OrderResponse(
        Long id,
        Long templeId,
        OrderStatus status,
        String devoteeName,
        String devoteePhone,
        String birthStar,
        LocalDate offeringDate,
        BigDecimal totalAmount,
        long totalAmountPaise,
        String currency,
        Instant createdAt,
        List<OrderItemResponse> items
) {

    public static OrderResponse from(VazhipaduOrder order) {
        return from(order, order.getItems().stream().map(OrderItemResponse::from).toList());
    }

    public static OrderResponse from(VazhipaduOrder order, List<OrderItemResponse> itemResponses) {
        return new OrderResponse(
                order.getId(),
                order.getTempleId(),
                order.getStatus(),
                order.getDevoteeName(),
                order.getDevoteePhone(),
                order.getBirthStar().getDisplayName(),
                order.getOfferingDate(),
                order.getTotalAmount().toRupees(),
                order.getTotalAmountPaise(),
                "INR",
                order.getCreatedAt(),
                itemResponses
        );
    }
}
