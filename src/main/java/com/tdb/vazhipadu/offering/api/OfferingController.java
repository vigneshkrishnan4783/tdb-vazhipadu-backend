package com.tdb.vazhipadu.offering.api;

import com.tdb.vazhipadu.offering.api.dto.CreateOfferingRequest;
import com.tdb.vazhipadu.offering.api.dto.OfferingResponse;
import com.tdb.vazhipadu.offering.api.dto.UpdateOfferingRequest;
import com.tdb.vazhipadu.offering.service.OfferingService;
import jakarta.validation.Valid;
import java.net.URI;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/temples/{templeId}/offerings")
public class OfferingController {

    private final OfferingService offeringService;

    public OfferingController(OfferingService offeringService) {
        this.offeringService = offeringService;
    }

    @PostMapping
    public ResponseEntity<OfferingResponse> createOffering(
            @PathVariable Long templeId,
            @Valid @RequestBody CreateOfferingRequest request
    ) {
        OfferingResponse created = offeringService.createOffering(templeId, request);
        URI location = URI.create("/api/v1/temples/" + templeId + "/offerings/" + created.id());
        return ResponseEntity.created(location).body(created);
    }

    @GetMapping
    public List<OfferingResponse> listOfferings(
            @PathVariable Long templeId,
            @RequestParam(defaultValue = "false") boolean activeOnly
    ) {
        return offeringService.listOfferings(templeId, activeOnly);
    }

    @GetMapping("/{offeringId}")
    public OfferingResponse getOffering(
            @PathVariable Long templeId,
            @PathVariable Long offeringId
    ) {
        return offeringService.getOffering(templeId, offeringId);
    }

    @PatchMapping("/{offeringId}")
    public OfferingResponse updateOffering(
            @PathVariable Long templeId,
            @PathVariable Long offeringId,
            @Valid @RequestBody UpdateOfferingRequest request
    ) {
        return offeringService.updateOffering(templeId, offeringId, request);
    }
}
