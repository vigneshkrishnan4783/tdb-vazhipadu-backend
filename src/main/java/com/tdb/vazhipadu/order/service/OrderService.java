package com.tdb.vazhipadu.order.service;

import com.tdb.vazhipadu.common.api.PagedResponse;
import com.tdb.vazhipadu.common.exception.BusinessRuleViolationException;
import com.tdb.vazhipadu.common.exception.ConflictException;
import com.tdb.vazhipadu.common.exception.ResourceNotFoundException;
import com.tdb.vazhipadu.config.ClockConfig;
import com.tdb.vazhipadu.offering.domain.Offering;
import com.tdb.vazhipadu.offering.domain.OfferingDailyQuota;
import com.tdb.vazhipadu.offering.repository.OfferingDailyQuotaRepository;
import com.tdb.vazhipadu.offering.repository.OfferingRepository;
import com.tdb.vazhipadu.order.api.dto.CancelOrderRequest;
import com.tdb.vazhipadu.order.api.dto.CreateOrderRequest;
import com.tdb.vazhipadu.order.api.dto.OrderItemRequest;
import com.tdb.vazhipadu.order.api.dto.OrderItemResponse;
import com.tdb.vazhipadu.order.api.dto.OrderResponse;
import com.tdb.vazhipadu.order.domain.Nakshatra;
import com.tdb.vazhipadu.order.domain.OrderItem;
import com.tdb.vazhipadu.order.domain.OrderStatus;
import com.tdb.vazhipadu.order.domain.PhoneNumberNormalizer;
import com.tdb.vazhipadu.order.domain.VazhipaduOrder;
import com.tdb.vazhipadu.order.repository.OrderItemRepository;
import com.tdb.vazhipadu.order.repository.OrderRepository;
import com.tdb.vazhipadu.order.repository.OrderSpecifications;
import com.tdb.vazhipadu.temple.domain.Temple;
import com.tdb.vazhipadu.temple.service.TempleService;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class OrderService {

    public static final int DEFAULT_PAGE_SIZE = 20;
    public static final int MAX_PAGE_SIZE = 100;

    private static final Sort STABLE_ORDER_SORT = Sort.by(
            Sort.Order.desc("createdAt"),
            Sort.Order.desc("id")
    );

    private final OrderRepository orderRepository;
    private final OrderItemRepository orderItemRepository;
    private final OfferingRepository offeringRepository;
    private final OfferingDailyQuotaRepository quotaRepository;
    private final TempleService templeService;
    private final Clock clock;

    public OrderService(
            OrderRepository orderRepository,
            OrderItemRepository orderItemRepository,
            OfferingRepository offeringRepository,
            OfferingDailyQuotaRepository quotaRepository,
            TempleService templeService,
            Clock clock
    ) {
        this.orderRepository = orderRepository;
        this.orderItemRepository = orderItemRepository;
        this.offeringRepository = offeringRepository;
        this.quotaRepository = quotaRepository;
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

        // Acquire PESSIMISTIC_WRITE locks on Offerings in ascending ID order to prevent both
        // phantom-read races on initial daily quota creation and deadlocks across multi-item orders.
        List<Long> sortedOfferingIds = uniqueOfferingIds.stream().sorted().toList();
        Map<Long, Offering> offeringsById = offeringRepository
                .findAllByTempleIdAndIdInOrderByIdAscForUpdate(templeId, sortedOfferingIds)
                .stream()
                .collect(Collectors.toMap(Offering::getId, Function.identity()));

        // Enforce daily limits in deterministic offering ID order under the acquired row locks.
        List<OrderItemRequest> sortedItems = request.items().stream()
                .sorted(Comparator.comparing(OrderItemRequest::offeringId))
                .toList();

        for (OrderItemRequest itemRequest : sortedItems) {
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
            reserveDailyQuota(offering, request.offeringDate(), itemRequest.quantity());
        }

        VazhipaduOrder order = new VazhipaduOrder(
                temple,
                request.devoteeName(),
                normalizedPhone,
                birthStar,
                request.offeringDate(),
                Instant.now(clock).truncatedTo(ChronoUnit.MICROS)
        );

        for (OrderItemRequest itemRequest : request.items()) {
            Offering offering = offeringsById.get(itemRequest.offeringId());
            order.addItem(new OrderItem(offering, itemRequest.quantity()));
        }

        VazhipaduOrder saved = orderRepository.save(order);
        return OrderResponse.from(saved);
    }

    private void reserveDailyQuota(Offering offering, LocalDate offeringDate, int requestedQuantity) {
        OfferingDailyQuota quota = quotaRepository
                .findByOfferingIdAndOfferingDate(offering.getId(), offeringDate)
                .orElseGet(() -> new OfferingDailyQuota(offering, offeringDate));

        Integer dailyLimit = offering.getDailyLimit();
        if (dailyLimit != null && quota.getBookedQuantity() + requestedQuantity > dailyLimit) {
            int remaining = Math.max(0, dailyLimit - quota.getBookedQuantity());
            throw new ConflictException(
                    "DAILY_LIMIT_EXCEEDED",
                    "Offering '" + offering.getName() + "' has reached its daily limit of " + dailyLimit
                            + " for " + offeringDate + " (requested: " + requestedQuantity + ", remaining: " + remaining + ")"
            );
        }

        quota.reserve(requestedQuantity);
        quotaRepository.save(quota);
    }

    @Transactional
    public OrderResponse cancelOrder(Long orderId, CancelOrderRequest request) {
        // Lock the order row first so concurrent cancellation requests cannot double-release quotas.
        VazhipaduOrder order = orderRepository.findByIdForUpdate(orderId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "ORDER_NOT_FOUND",
                        "Order not found with id: " + orderId
                ));

        if (order.getStatus() == OrderStatus.CANCELLED) {
            throw new ConflictException(
                    "ORDER_ALREADY_CANCELLED",
                    "Order " + orderId + " is already cancelled"
            );
        }

        List<OrderItem> items = orderItemRepository.findAllByOrderIdInOrderByIdAsc(List.of(orderId));
        List<Long> sortedOfferingIds = items.stream()
                .map(OrderItem::getOfferingId)
                .distinct()
                .sorted()
                .toList();

        // Acquire Offering row locks in ascending ID order (matching createOrder) to stay deadlock-free.
        if (!sortedOfferingIds.isEmpty()) {
            offeringRepository.findAllByTempleIdAndIdInOrderByIdAscForUpdate(order.getTempleId(), sortedOfferingIds);
            List<OrderItem> sortedItems = items.stream()
                    .sorted(Comparator.comparing(OrderItem::getOfferingId))
                    .toList();
            for (OrderItem item : sortedItems) {
                quotaRepository.findByOfferingIdAndOfferingDate(item.getOfferingId(), order.getOfferingDate())
                        .ifPresent(quota -> {
                            quota.release(item.getQuantity());
                            quotaRepository.save(quota);
                        });
            }
        }

        String reason = request != null ? request.reason() : null;
        order.cancel(Instant.now(clock).truncatedTo(ChronoUnit.MICROS), reason);
        VazhipaduOrder saved = orderRepository.save(order);
        List<OrderItemResponse> itemResponses = items.stream().map(OrderItemResponse::from).toList();
        return OrderResponse.from(saved, itemResponses);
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

    @Transactional(readOnly = true)
    public PagedResponse<OrderResponse> searchOrders(
            Long templeId,
            LocalDate offeringDate,
            OrderStatus status,
            String rawPhone,
            int page,
            int size,
            String cursorToken
    ) {
        templeService.requireTemple(templeId);

        if (page < 0) {
            throw new IllegalArgumentException("Page index must be 0 or greater");
        }
        if (size < 1 || size > MAX_PAGE_SIZE) {
            throw new IllegalArgumentException("Page size must be between 1 and " + MAX_PAGE_SIZE);
        }

        String normalizedPhone = rawPhone != null && !rawPhone.isBlank()
                ? PhoneNumberNormalizer.normalize(rawPhone)
                : null;

        if (cursorToken != null && !cursorToken.isBlank()) {
            if (page > 0) {
                throw new IllegalArgumentException("Cannot combine non-zero 'page' with 'cursor'; use either offset or keyset pagination");
            }
            OrderCursor cursor = OrderCursor.decode(cursorToken);
            Specification<VazhipaduOrder> spec = OrderSpecifications.matching(
                    templeId, offeringDate, status, normalizedPhone, cursor
            );
            // Fetch size + 1 via fluent query without executing a separate COUNT(*) query.
            List<VazhipaduOrder> fetched = orderRepository.findBy(
                    spec,
                    q -> q.sortBy(STABLE_ORDER_SORT).limit(size + 1).all()
            );
            boolean hasNext = fetched.size() > size;
            List<VazhipaduOrder> pageRows = hasNext ? fetched.subList(0, size) : fetched;
            List<OrderResponse> responses = hydrateOrdersWithItems(pageRows);
            String nextCursor = hasNext && !pageRows.isEmpty()
                    ? new OrderCursor(
                            pageRows.get(pageRows.size() - 1).getCreatedAt(),
                            pageRows.get(pageRows.size() - 1).getId()
                    ).encode()
                    : null;
            return PagedResponse.ofCursor(responses, size, hasNext, nextCursor);
        }

        Specification<VazhipaduOrder> spec = OrderSpecifications.matching(
                templeId, offeringDate, status, normalizedPhone, null
        );
        Pageable pageable = PageRequest.of(page, size, STABLE_ORDER_SORT);
        Page<VazhipaduOrder> resultPage = orderRepository.findAll(spec, pageable);
        List<VazhipaduOrder> pageRows = resultPage.getContent();
        List<OrderResponse> responses = hydrateOrdersWithItems(pageRows);

        String nextCursor = resultPage.hasNext() && !pageRows.isEmpty()
                ? new OrderCursor(
                        pageRows.get(pageRows.size() - 1).getCreatedAt(),
                        pageRows.get(pageRows.size() - 1).getId()
                ).encode()
                : null;

        return PagedResponse.ofOffset(
                responses,
                resultPage.getNumber(),
                resultPage.getSize(),
                resultPage.getTotalElements(),
                resultPage.getTotalPages(),
                resultPage.hasNext(),
                resultPage.hasPrevious(),
                nextCursor
        );
    }

    private List<OrderResponse> hydrateOrdersWithItems(List<VazhipaduOrder> orders) {
        if (orders.isEmpty()) {
            return List.of();
        }
        List<Long> orderIds = orders.stream().map(VazhipaduOrder::getId).toList();
        Map<Long, List<OrderItemResponse>> itemsByOrderId = orderItemRepository
                .findAllByOrderIdInOrderByIdAsc(orderIds)
                .stream()
                .collect(Collectors.groupingBy(
                        OrderItem::getOrderId,
                        Collectors.mapping(OrderItemResponse::from, Collectors.toList())
                ));

        return orders.stream()
                .map(order -> OrderResponse.from(order, itemsByOrderId.getOrDefault(order.getId(), List.of())))
                .toList();
    }
}
