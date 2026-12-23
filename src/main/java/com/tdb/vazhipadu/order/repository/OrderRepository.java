package com.tdb.vazhipadu.order.repository;

import com.tdb.vazhipadu.order.domain.OrderStatus;
import com.tdb.vazhipadu.order.domain.VazhipaduOrder;
import jakarta.persistence.LockModeType;
import java.time.Instant;
import java.util.Optional;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface OrderRepository extends JpaRepository<VazhipaduOrder, Long>, JpaSpecificationExecutor<VazhipaduOrder> {

    @EntityGraph(attributePaths = "items")
    Optional<VazhipaduOrder> findWithItemsById(Long id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT o FROM VazhipaduOrder o WHERE o.id = :id")
    Optional<VazhipaduOrder> findByIdForUpdate(@Param("id") Long id);

    @Query("""
            SELECT COUNT(o)
            FROM VazhipaduOrder o
            WHERE o.templeId = :templeId
              AND o.status = :status
              AND o.createdAt >= :startInclusive
              AND o.createdAt < :endExclusive
            """)
    long countByTempleAndStatusInCreatedWindow(
            @Param("templeId") Long templeId,
            @Param("status") OrderStatus status,
            @Param("startInclusive") Instant startInclusive,
            @Param("endExclusive") Instant endExclusive
    );

    @Query("""
            SELECT COALESCE(SUM(o.totalAmountPaise), 0)
            FROM VazhipaduOrder o
            WHERE o.templeId = :templeId
              AND o.status = :status
              AND o.createdAt >= :startInclusive
              AND o.createdAt < :endExclusive
            """)
    long sumTotalPaiseByTempleAndStatusInCreatedWindow(
            @Param("templeId") Long templeId,
            @Param("status") OrderStatus status,
            @Param("startInclusive") Instant startInclusive,
            @Param("endExclusive") Instant endExclusive
    );
}
