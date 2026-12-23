package com.tdb.vazhipadu.offering.repository;

import com.tdb.vazhipadu.offering.domain.Offering;
import jakarta.persistence.LockModeType;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface OfferingRepository extends JpaRepository<Offering, Long> {

    boolean existsByTempleIdAndNormalizedName(Long templeId, String normalizedName);

    boolean existsByTempleIdAndNormalizedNameAndIdNot(Long templeId, String normalizedName, Long id);

    Optional<Offering> findByIdAndTempleId(Long id, Long templeId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT o FROM Offering o WHERE o.id = :id AND o.templeId = :templeId")
    Optional<Offering> findByIdAndTempleIdForUpdate(@Param("id") Long id, @Param("templeId") Long templeId);

    List<Offering> findAllByTempleIdOrderByIdAsc(Long templeId);

    List<Offering> findAllByTempleIdAndActiveTrueOrderByIdAsc(Long templeId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT o FROM Offering o WHERE o.templeId = :templeId AND o.id IN :ids ORDER BY o.id ASC")
    List<Offering> findAllByTempleIdAndIdInOrderByIdAscForUpdate(
            @Param("templeId") Long templeId,
            @Param("ids") Collection<Long> ids
    );
}
