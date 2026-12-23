package com.tdb.vazhipadu.order.domain;

import com.tdb.vazhipadu.common.domain.Money;
import com.tdb.vazhipadu.offering.domain.Offering;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

@Entity
@Table(name = "order_items")
public class OrderItem {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "order_id", nullable = false, updatable = false)
    private VazhipaduOrder order;

    @Column(name = "order_id", insertable = false, updatable = false)
    private Long orderId;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "offering_id", nullable = false, updatable = false)
    private Offering offering;

    @Column(name = "offering_id", insertable = false, updatable = false)
    private Long offeringId;

    @Column(name = "offering_name_snapshot", nullable = false, length = 120)
    private String offeringNameSnapshot;

    @Column(name = "unit_price_paise", nullable = false)
    private long unitPricePaise;

    @Column(nullable = false)
    private int quantity;

    @Column(name = "line_total_paise", nullable = false)
    private long lineTotalPaise;

    protected OrderItem() {
    }

    public OrderItem(Offering offering, int quantity) {
        if (quantity <= 0) {
            throw new IllegalArgumentException("Order item quantity must be positive");
        }
        Money unitPrice = offering.getPrice();
        Money lineTotal = unitPrice.multiply(quantity);
        this.offering = offering;
        this.offeringId = offering.getId();
        this.offeringNameSnapshot = offering.getName();
        this.unitPricePaise = unitPrice.paise();
        this.quantity = quantity;
        this.lineTotalPaise = lineTotal.paise();
    }

    void attachTo(VazhipaduOrder order) {
        this.order = order;
    }

    public Long getId() {
        return id;
    }

    public Long getOrderId() {
        return orderId != null ? orderId : (order != null ? order.getId() : null);
    }

    public Long getOfferingId() {
        return offeringId;
    }

    public String getOfferingNameSnapshot() {
        return offeringNameSnapshot;
    }

    public long getUnitPricePaise() {
        return unitPricePaise;
    }

    public Money getUnitPrice() {
        return Money.ofPaise(unitPricePaise);
    }

    public int getQuantity() {
        return quantity;
    }

    public long getLineTotalPaise() {
        return lineTotalPaise;
    }

    public Money getLineTotal() {
        return Money.ofPaise(lineTotalPaise);
    }
}
