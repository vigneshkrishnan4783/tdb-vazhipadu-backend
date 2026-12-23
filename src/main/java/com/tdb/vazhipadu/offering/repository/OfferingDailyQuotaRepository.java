package com.tdb.vazhipadu.offering.repository;

import com.tdb.vazhipadu.offering.domain.OfferingDailyQuota;
import java.time.LocalDate;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface OfferingDailyQuotaRepository extends JpaRepository<OfferingDailyQuota, Long> {

    Optional<OfferingDailyQuota> findByOfferingIdAndOfferingDate(Long offeringId, LocalDate offeringDate);
}
