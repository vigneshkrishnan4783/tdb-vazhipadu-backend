package com.tdb.vazhipadu.temple.api.dto;

import com.tdb.vazhipadu.temple.domain.Temple;
import java.time.Instant;

public record TempleResponse(
        Long id,
        String code,
        String name,
        String location,
        Instant createdAt
) {

    public static TempleResponse from(Temple temple) {
        return new TempleResponse(
                temple.getId(),
                temple.getCode(),
                temple.getName(),
                temple.getLocation(),
                temple.getCreatedAt()
        );
    }
}
