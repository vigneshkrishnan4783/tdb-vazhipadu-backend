package com.tdb.vazhipadu.order.domain;

import com.tdb.vazhipadu.common.domain.Money;
import com.tdb.vazhipadu.temple.domain.Temple;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

@Entity
@Table(name = "orders")
public class VazhipaduOrder {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "temple_id", nullable = false, updatable = false)
    private Temple temple;

    @Column(name = "temple_id", insertable = false, updatable = false)
    private Long templeId;

    @Column(name = "devotee_name", nullable = false, length = 120)
    private String devoteeName;

    @Column(name = "devotee_phone", nullable = false, length = 20)
    private String devoteePhone;

    @Enumerated(EnumType.STRING)
    @Column(name = "birth_star", nullable = false, length = 32)
    private Nakshatra birthStar;

    @Column(name = "offering_date", nullable = false)
    private LocalDate offeringDate;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private OrderStatus status;

    @Column(name = "total_amount_paise", nullable = false)
    private long totalAmountPaise;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "cancelled_at")
    private Instant cancelledAt;

    @Column(name = "cancellation_reason", length = 250)
    private String cancellationReason;

    @OneToMany(mappedBy = "order", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("id ASC")
    private List<OrderItem> items = new ArrayList<>();

    protected VazhipaduOrder() {
    }

    public VazhipaduOrder(
            Temple temple,
            String devoteeName,
            String devoteePhone,
            Nakshatra birthStar,
            LocalDate offeringDate,
            Instant createdAt
    ) {
        this.temple = temple;
        this.templeId = temple.getId();
        this.devoteeName = devoteeName.trim();
        this.devoteePhone = devoteePhone;
        this.birthStar = birthStar;
        this.offeringDate = offeringDate;
        this.status = OrderStatus.CONFIRMED;
        this.totalAmountPaise = 0L;
        this.createdAt = createdAt;
    }

    public void addItem(OrderItem item) {
        item.attachTo(this);
        this.items.add(item);
        this.totalAmountPaise = Money.ofPaise(this.totalAmountPaise)
                .plus(Money.ofPaise(item.getLineTotalPaise()))
                .paise();
    }

    public Long getId() {
        return id;
    }

    public Long getTempleId() {
        return templeId;
    }

    public String getDevoteeName() {
        return devoteeName;
    }

    public String getDevoteePhone() {
        return devoteePhone;
    }

    public Nakshatra getBirthStar() {
        return birthStar;
    }

    public LocalDate getOfferingDate() {
        return offeringDate;
    }

    public OrderStatus getStatus() {
        return status;
    }

    public long getTotalAmountPaise() {
        return totalAmountPaise;
    }

    public Money getTotalAmount() {
        return Money.ofPaise(totalAmountPaise);
    }

    public void cancel(Instant cancelledAt, String reason) {
        this.status = OrderStatus.CANCELLED;
        this.cancelledAt = cancelledAt;
        this.cancellationReason = reason != null && !reason.isBlank() ? reason.trim() : null;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getCancelledAt() {
        return cancelledAt;
    }

    public String getCancellationReason() {
        return cancellationReason;
    }

    public List<OrderItem> getItems() {
        return Collections.unmodifiableList(items);
    }
}
