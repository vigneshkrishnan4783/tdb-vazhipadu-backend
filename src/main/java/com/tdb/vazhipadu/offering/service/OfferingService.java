package com.tdb.vazhipadu.offering.service;

import com.tdb.vazhipadu.common.domain.Money;
import com.tdb.vazhipadu.common.exception.ConflictException;
import com.tdb.vazhipadu.common.exception.ResourceNotFoundException;
import com.tdb.vazhipadu.offering.api.dto.CreateOfferingRequest;
import com.tdb.vazhipadu.offering.api.dto.OfferingResponse;
import com.tdb.vazhipadu.offering.api.dto.UpdateOfferingRequest;
import com.tdb.vazhipadu.offering.domain.Offering;
import com.tdb.vazhipadu.offering.repository.OfferingRepository;
import com.tdb.vazhipadu.temple.domain.Temple;
import com.tdb.vazhipadu.temple.service.TempleService;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class OfferingService {

    private final OfferingRepository offeringRepository;
    private final TempleService templeService;
    private final Clock clock;

    public OfferingService(
            OfferingRepository offeringRepository,
            TempleService templeService,
            Clock clock
    ) {
        this.offeringRepository = offeringRepository;
        this.templeService = templeService;
        this.clock = clock;
    }

    @Transactional
    public OfferingResponse createOffering(Long templeId, CreateOfferingRequest request) {
        Temple temple = templeService.requireTemple(templeId);
        String normalizedName = Offering.normalizeName(request.name());
        if (offeringRepository.existsByTempleIdAndNormalizedName(templeId, normalizedName)) {
            throw new ConflictException(
                    "OFFERING_ALREADY_EXISTS",
                    "An offering named '" + request.name().trim() + "' already exists for temple " + templeId
            );
        }

        Money price = Money.ofRupees(request.price());
        Offering offering = new Offering(
                temple,
                request.name(),
                price,
                request.resolvedActive(),
                request.dailyLimit(),
                Instant.now(clock)
        );
        return OfferingResponse.from(offeringRepository.save(offering));
    }

    @Transactional(readOnly = true)
    public List<OfferingResponse> listOfferings(Long templeId, boolean activeOnly) {
        templeService.requireTemple(templeId);
        List<Offering> offerings = activeOnly
                ? offeringRepository.findAllByTempleIdAndActiveTrueOrderByIdAsc(templeId)
                : offeringRepository.findAllByTempleIdOrderByIdAsc(templeId);
        return offerings.stream().map(OfferingResponse::from).toList();
    }

    @Transactional(readOnly = true)
    public OfferingResponse getOffering(Long templeId, Long offeringId) {
        templeService.requireTemple(templeId);
        Offering offering = offeringRepository.findByIdAndTempleId(offeringId, templeId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "OFFERING_NOT_FOUND",
                        "Offering " + offeringId + " not found for temple " + templeId
                ));
        return OfferingResponse.from(offering);
    }

    @Transactional
    public OfferingResponse updateOffering(Long templeId, Long offeringId, UpdateOfferingRequest request) {
        templeService.requireTemple(templeId);
        Offering offering = offeringRepository.findByIdAndTempleIdForUpdate(offeringId, templeId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "OFFERING_NOT_FOUND",
                        "Offering " + offeringId + " not found for temple " + templeId
                ));

        if (request.name() != null) {
            if (request.name().isBlank()) {
                throw new IllegalArgumentException("Offering name must not be blank");
            }
            String normalizedName = Offering.normalizeName(request.name());
            if (offeringRepository.existsByTempleIdAndNormalizedNameAndIdNot(templeId, normalizedName, offeringId)) {
                throw new ConflictException(
                        "OFFERING_ALREADY_EXISTS",
                        "An offering named '" + request.name().trim() + "' already exists for temple " + templeId
                );
            }
        }

        Money updatedPrice = request.price() != null ? Money.ofRupees(request.price()) : null;
        boolean clearLimit = Boolean.TRUE.equals(request.clearDailyLimit());
        if (clearLimit && request.dailyLimit() != null) {
            throw new IllegalArgumentException("Cannot specify both 'dailyLimit' and 'clearDailyLimit=true'");
        }
        offering.updateDetails(request.name(), updatedPrice, request.active(), request.dailyLimit(), clearLimit, Instant.now(clock));
        return OfferingResponse.from(offeringRepository.save(offering));
    }
}
