package com.tdb.vazhipadu.offering.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.time.LocalDate;

@Entity
@Table(name = "offering_daily_quotas")
public class OfferingDailyQuota {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "offering_id", nullable = false, updatable = false)
    private Offering offering;

    @Column(name = "offering_id", insertable = false, updatable = false)
    private Long offeringId;

    @Column(name = "offering_date", nullable = false, updatable = false)
    private LocalDate offeringDate;

    @Column(name = "booked_quantity", nullable = false)
    private int bookedQuantity;

    protected OfferingDailyQuota() {
    }

    public OfferingDailyQuota(Offering offering, LocalDate offeringDate) {
        this.offering = offering;
        this.offeringId = offering.getId();
        this.offeringDate = offeringDate;
        this.bookedQuantity = 0;
    }

    public void reserve(int quantity) {
        if (quantity <= 0) {
            throw new IllegalArgumentException("Reserved quantity must be positive");
        }
        this.bookedQuantity = Math.addExact(this.bookedQuantity, quantity);
    }

    public void release(int quantity) {
        if (quantity <= 0) {
            throw new IllegalArgumentException("Released quantity must be positive");
        }
        if (quantity > this.bookedQuantity) {
            throw new IllegalStateException(
                    "Cannot release " + quantity + " units when only " + this.bookedQuantity + " are booked"
            );
        }
        this.bookedQuantity -= quantity;
    }

    public Long getId() {
        return id;
    }

    public Long getOfferingId() {
        return offeringId;
    }

    public LocalDate getOfferingDate() {
        return offeringDate;
    }

    public int getBookedQuantity() {
        return bookedQuantity;
    }
}
