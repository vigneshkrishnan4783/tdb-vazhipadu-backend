package com.tdb.vazhipadu.temple.api;

import com.tdb.vazhipadu.temple.api.dto.CreateTempleRequest;
import com.tdb.vazhipadu.temple.api.dto.TempleResponse;
import com.tdb.vazhipadu.temple.service.TempleService;
import jakarta.validation.Valid;
import java.net.URI;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/temples")
public class TempleController {

    private final TempleService templeService;

    public TempleController(TempleService templeService) {
        this.templeService = templeService;
    }

    @PostMapping
    public ResponseEntity<TempleResponse> createTemple(@Valid @RequestBody CreateTempleRequest request) {
        TempleResponse created = templeService.createTemple(request);
        return ResponseEntity.created(URI.create("/api/v1/temples/" + created.id())).body(created);
    }

    @GetMapping
    public List<TempleResponse> listTemples() {
        return templeService.listTemples();
    }

    @GetMapping("/{templeId}")
    public TempleResponse getTemple(@PathVariable Long templeId) {
        return templeService.getTemple(templeId);
    }
}
