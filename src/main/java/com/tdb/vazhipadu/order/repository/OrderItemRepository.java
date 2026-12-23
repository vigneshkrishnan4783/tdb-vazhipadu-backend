package com.tdb.vazhipadu.order.repository;

import com.tdb.vazhipadu.order.domain.OrderItem;
import java.util.Collection;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface OrderItemRepository extends JpaRepository<OrderItem, Long> {

    List<OrderItem> findAllByOrderIdInOrderByIdAsc(Collection<Long> orderIds);
}
