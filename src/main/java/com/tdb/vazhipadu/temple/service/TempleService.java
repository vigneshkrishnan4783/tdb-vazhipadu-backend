package com.tdb.vazhipadu.temple.service;

import com.tdb.vazhipadu.common.exception.ConflictException;
import com.tdb.vazhipadu.common.exception.ResourceNotFoundException;
import com.tdb.vazhipadu.temple.api.dto.CreateTempleRequest;
import com.tdb.vazhipadu.temple.api.dto.TempleResponse;
import com.tdb.vazhipadu.temple.domain.Temple;
import com.tdb.vazhipadu.temple.repository.TempleRepository;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Locale;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class TempleService {

    private final TempleRepository templeRepository;
    private final Clock clock;

    public TempleService(TempleRepository templeRepository, Clock clock) {
        this.templeRepository = templeRepository;
        this.clock = clock;
    }

    @Transactional
    public TempleResponse createTemple(CreateTempleRequest request) {
        String normalizedCode = request.code().trim().toUpperCase(Locale.ROOT);
        if (templeRepository.existsByCode(normalizedCode)) {
            throw new ConflictException("TEMPLE_ALREADY_EXISTS", "Temple already exists with code: " + normalizedCode);
        }
        Temple temple = new Temple(normalizedCode, request.name(), request.location(), Instant.now(clock));
        return TempleResponse.from(templeRepository.save(temple));
    }

    @Transactional(readOnly = true)
    public List<TempleResponse> listTemples() {
        return templeRepository.findAllByOrderByIdAsc().stream()
                .map(TempleResponse::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public TempleResponse getTemple(Long templeId) {
        return TempleResponse.from(requireTemple(templeId));
    }

    @Transactional(readOnly = true)
    public Temple requireTemple(Long templeId) {
        return templeRepository.findById(templeId)
                .orElseThrow(() -> new ResourceNotFoundException("TEMPLE_NOT_FOUND", "Temple not found with id: " + templeId));
    }
}
