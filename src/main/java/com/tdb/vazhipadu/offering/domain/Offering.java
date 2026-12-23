package com.tdb.vazhipadu.offering.domain;

import com.tdb.vazhipadu.common.domain.Money;
import com.tdb.vazhipadu.temple.domain.Temple;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.Locale;

@Entity
@Table(name = "offerings")
public class Offering {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "temple_id", nullable = false, updatable = false)
    private Temple temple;

    @Column(name = "temple_id", insertable = false, updatable = false)
    private Long templeId;

    @Column(nullable = false, length = 120)
    private String name;

    @Column(name = "normalized_name", nullable = false, length = 120)
    private String normalizedName;

    @Column(name = "price_paise", nullable = false)
    private long pricePaise;

    @Column(nullable = false)
    private boolean active;

    @Column(name = "daily_limit")
    private Integer dailyLimit;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected Offering() {
    }

    public Offering(Temple temple, String name, Money price, boolean active, Integer dailyLimit, Instant now) {
        this.temple = temple;
        this.templeId = temple.getId();
        setName(name);
        setPrice(price);
        setDailyLimit(dailyLimit);
        this.active = active;
        this.createdAt = now;
        this.updatedAt = now;
    }

    public static String normalizeName(String rawName) {
        return rawName.trim().toLowerCase(Locale.ROOT);
    }

    public void updateDetails(
            String newName,
            Money newPrice,
            Boolean newActive,
            Integer newDailyLimit,
            boolean clearDailyLimit,
            Instant now
    ) {
        if (newName != null) {
            setName(newName);
        }
        if (newPrice != null) {
            setPrice(newPrice);
        }
        if (newActive != null) {
            this.active = newActive;
        }
        if (clearDailyLimit) {
            this.dailyLimit = null;
        } else if (newDailyLimit != null) {
            setDailyLimit(newDailyLimit);
        }
        this.updatedAt = now;
    }

    private void setName(String name) {
        String trimmed = name.trim();
        if (trimmed.isEmpty()) {
            throw new IllegalArgumentException("Offering name must not be blank");
        }
        this.name = trimmed;
        this.normalizedName = normalizeName(trimmed);
    }

    private void setPrice(Money price) {
        if (price.paise() <= 0) {
            throw new IllegalArgumentException("Offering price must be greater than zero");
        }
        this.pricePaise = price.paise();
    }

    private void setDailyLimit(Integer dailyLimit) {
        if (dailyLimit != null && dailyLimit <= 0) {
            throw new IllegalArgumentException("Daily limit must be a positive integer");
        }
        this.dailyLimit = dailyLimit;
    }

    public Long getId() {
        return id;
    }

    public Temple getTemple() {
        return temple;
    }

    public Long getTempleId() {
        return templeId;
    }

    public String getName() {
        return name;
    }

    public String getNormalizedName() {
        return normalizedName;
    }

    public long getPricePaise() {
        return pricePaise;
    }

    public Money getPrice() {
        return Money.ofPaise(pricePaise);
    }

    public boolean isActive() {
        return active;
    }

    public Integer getDailyLimit() {
        return dailyLimit;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }
}
