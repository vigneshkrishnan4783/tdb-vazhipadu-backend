package com.tdb.vazhipadu.order.api;

import com.tdb.vazhipadu.common.api.PagedResponse;
import com.tdb.vazhipadu.order.api.dto.CancelOrderRequest;
import com.tdb.vazhipadu.order.api.dto.CreateOrderRequest;
import com.tdb.vazhipadu.order.api.dto.OrderResponse;
import com.tdb.vazhipadu.order.domain.OrderStatus;
import com.tdb.vazhipadu.order.service.OrderService;
import jakarta.validation.Valid;
import java.net.URI;
import java.time.LocalDate;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class OrderController {

    private final OrderService orderService;

    public OrderController(OrderService orderService) {
        this.orderService = orderService;
    }

    @PostMapping("/api/v1/temples/{templeId}/orders")
    public ResponseEntity<OrderResponse> createOrder(
            @PathVariable Long templeId,
            @Valid @RequestBody CreateOrderRequest request
    ) {
        OrderResponse created = orderService.createOrder(templeId, request);
        return ResponseEntity.created(URI.create("/api/v1/orders/" + created.id())).body(created);
    }

    @GetMapping("/api/v1/temples/{templeId}/orders")
    public PagedResponse<OrderResponse> searchOrders(
            @PathVariable Long templeId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
            @RequestParam(required = false) OrderStatus status,
            @RequestParam(required = false) String phone,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(required = false) String cursor
    ) {
        return orderService.searchOrders(templeId, date, status, phone, page, size, cursor);
    }

    @GetMapping("/api/v1/orders/{orderId}")
    public OrderResponse getOrder(@PathVariable Long orderId) {
        return orderService.getOrder(orderId);
    }

    @PostMapping("/api/v1/orders/{orderId}/cancel")
    public OrderResponse cancelOrder(
            @PathVariable Long orderId,
            @Valid @RequestBody(required = false) CancelOrderRequest request
    ) {
        return orderService.cancelOrder(orderId, request);
    }
}
