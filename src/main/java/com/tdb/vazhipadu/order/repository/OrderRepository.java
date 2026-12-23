package com.tdb.vazhipadu.order.repository;

import com.tdb.vazhipadu.order.domain.VazhipaduOrder;
import java.util.Optional;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

public interface OrderRepository extends JpaRepository<VazhipaduOrder, Long> {

    @EntityGraph(attributePaths = "items")
    Optional<VazhipaduOrder> findWithItemsById(Long id);
}
