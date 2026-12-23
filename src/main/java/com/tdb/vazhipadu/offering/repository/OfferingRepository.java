package com.tdb.vazhipadu.offering.repository;

import com.tdb.vazhipadu.offering.domain.Offering;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface OfferingRepository extends JpaRepository<Offering, Long> {

    boolean existsByTempleIdAndNormalizedName(Long templeId, String normalizedName);

    boolean existsByTempleIdAndNormalizedNameAndIdNot(Long templeId, String normalizedName, Long id);

    Optional<Offering> findByIdAndTempleId(Long id, Long templeId);

    List<Offering> findAllByTempleIdOrderByIdAsc(Long templeId);

    List<Offering> findAllByTempleIdAndActiveTrueOrderByIdAsc(Long templeId);

    List<Offering> findAllByTempleIdAndIdInOrderByIdAsc(Long templeId, Collection<Long> ids);
}
