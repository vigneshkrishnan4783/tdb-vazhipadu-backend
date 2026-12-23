package com.tdb.vazhipadu.order.service;

import com.tdb.vazhipadu.common.exception.BusinessRuleViolationException;
import com.tdb.vazhipadu.common.exception.ResourceNotFoundException;
import com.tdb.vazhipadu.config.ClockConfig;
import com.tdb.vazhipadu.offering.domain.Offering;
import com.tdb.vazhipadu.offering.repository.OfferingRepository;
import com.tdb.vazhipadu.order.api.dto.CreateOrderRequest;
import com.tdb.vazhipadu.order.api.dto.OrderItemRequest;
import com.tdb.vazhipadu.order.api.dto.OrderResponse;
import com.tdb.vazhipadu.order.domain.Nakshatra;
import com.tdb.vazhipadu.order.domain.OrderItem;
import com.tdb.vazhipadu.order.domain.PhoneNumberNormalizer;
import com.tdb.vazhipadu.order.domain.VazhipaduOrder;
import com.tdb.vazhipadu.order.repository.OrderRepository;
import com.tdb.vazhipadu.temple.domain.Temple;
import com.tdb.vazhipadu.temple.service.TempleService;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class OrderService {

    private final OrderRepository orderRepository;
    private final OfferingRepository offeringRepository;
    private final TempleService templeService;
    private final Clock clock;

    public OrderService(
            OrderRepository orderRepository,
            OfferingRepository offeringRepository,
            TempleService templeService,
            Clock clock
    ) {
        this.orderRepository = orderRepository;
        this.offeringRepository = offeringRepository;
        this.templeService = templeService;
        this.clock = clock;
    }

    @Transactional
    public OrderResponse createOrder(Long templeId, CreateOrderRequest request) {
        Temple temple = templeService.requireTemple(templeId);

        LocalDate todayIst = LocalDate.now(clock.withZone(ClockConfig.IST));
        if (request.offeringDate().isBefore(todayIst)) {
            throw new BusinessRuleViolationException(
                    "PAST_OFFERING_DATE",
                    "Offering date " + request.offeringDate() + " cannot be in the past (today IST is " + todayIst + ")"
            );
        }

        String normalizedPhone = PhoneNumberNormalizer.normalize(request.devoteePhone());
        Nakshatra birthStar = Nakshatra.parse(request.birthStar());

        Set<Long> uniqueOfferingIds = new HashSet<>();
        for (OrderItemRequest item : request.items()) {
            if (!uniqueOfferingIds.add(item.offeringId())) {
                throw new BusinessRuleViolationException(
                        "DUPLICATE_OFFERING_IN_ORDER",
                        "Duplicate offeringId " + item.offeringId() + " in order; combine quantities into a single line item"
                );
            }
        }

        List<Long> sortedOfferingIds = uniqueOfferingIds.stream().sorted().toList();
        Map<Long, Offering> offeringsById = offeringRepository
                .findAllByTempleIdAndIdInOrderByIdAsc(templeId, sortedOfferingIds)
                .stream()
                .collect(Collectors.toMap(Offering::getId, Function.identity()));

        VazhipaduOrder order = new VazhipaduOrder(
                temple,
                request.devoteeName(),
                normalizedPhone,
                birthStar,
                request.offeringDate(),
                Instant.now(clock)
        );

        for (OrderItemRequest itemRequest : request.items()) {
            Offering offering = offeringsById.get(itemRequest.offeringId());
            if (offering == null) {
                throw new ResourceNotFoundException(
                        "OFFERING_NOT_FOUND",
                        "Offering " + itemRequest.offeringId() + " not found for temple " + templeId
                );
            }
            if (!offering.isActive()) {
                throw new BusinessRuleViolationException(
                        "OFFERING_INACTIVE",
                        "Offering '" + offering.getName() + "' (id=" + offering.getId() + ") is currently inactive"
                );
            }
            order.addItem(new OrderItem(offering, itemRequest.quantity()));
        }

        VazhipaduOrder saved = orderRepository.save(order);
        return OrderResponse.from(saved);
    }

    @Transactional(readOnly = true)
    public OrderResponse getOrder(Long orderId) {
        VazhipaduOrder order = orderRepository.findWithItemsById(orderId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "ORDER_NOT_FOUND",
                        "Order not found with id: " + orderId
                ));
        return OrderResponse.from(order);
    }
}
