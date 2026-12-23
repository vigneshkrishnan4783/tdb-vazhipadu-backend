package com.tdb.vazhipadu.order.repository;

import com.tdb.vazhipadu.order.domain.OrderItem;
import com.tdb.vazhipadu.order.domain.OrderStatus;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface OrderItemRepository extends JpaRepository<OrderItem, Long> {

    List<OrderItem> findAllByOrderIdInOrderByIdAsc(Collection<Long> orderIds);

    interface OfferingCollectionRow {
        Long getOfferingId();

        String getOfferingName();

        long getTotalCount();

        long getTotalAmountPaise();
    }

    @Query("""
            SELECT oi.offeringId AS offeringId,
                   oRef.name AS offeringName,
                   COALESCE(SUM(oi.quantity), 0) AS totalCount,
                   COALESCE(SUM(oi.lineTotalPaise), 0) AS totalAmountPaise
            FROM OrderItem oi
            JOIN oi.order ord
            JOIN oi.offering oRef
            WHERE ord.templeId = :templeId
              AND ord.status = :status
              AND ord.createdAt >= :startInclusive
              AND ord.createdAt < :endExclusive
            GROUP BY oi.offeringId, oRef.name
            ORDER BY oi.offeringId ASC
            """)
    List<OfferingCollectionRow> aggregateCollectionByOffering(
            @Param("templeId") Long templeId,
            @Param("status") OrderStatus status,
            @Param("startInclusive") Instant startInclusive,
            @Param("endExclusive") Instant endExclusive
    );
}
