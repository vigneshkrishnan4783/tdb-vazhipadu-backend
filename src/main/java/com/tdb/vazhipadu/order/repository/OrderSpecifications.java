package com.tdb.vazhipadu.order.repository;

import com.tdb.vazhipadu.order.domain.OrderStatus;
import com.tdb.vazhipadu.order.domain.VazhipaduOrder;
import com.tdb.vazhipadu.order.service.OrderCursor;
import jakarta.persistence.criteria.Predicate;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import org.springframework.data.jpa.domain.Specification;

public final class OrderSpecifications {

    private OrderSpecifications() {
    }

    public static Specification<VazhipaduOrder> matching(
            Long templeId,
            LocalDate offeringDate,
            OrderStatus status,
            String normalizedPhone,
            OrderCursor cursor
    ) {
        return (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            predicates.add(cb.equal(root.get("templeId"), templeId));

            if (offeringDate != null) {
                predicates.add(cb.equal(root.get("offeringDate"), offeringDate));
            }
            if (status != null) {
                predicates.add(cb.equal(root.get("status"), status));
            }
            if (normalizedPhone != null) {
                predicates.add(cb.equal(root.get("devoteePhone"), normalizedPhone));
            }
            if (cursor != null) {
                Predicate olderTimestamp = cb.lessThan(root.get("createdAt"), cursor.createdAt());
                Predicate sameTimestampLowerId = cb.and(
                        cb.equal(root.get("createdAt"), cursor.createdAt()),
                        cb.lessThan(root.get("id"), cursor.id())
                );
                predicates.add(cb.or(olderTimestamp, sameTimestampLowerId));
            }
            return cb.and(predicates.toArray(new Predicate[0]));
        };
    }
}
