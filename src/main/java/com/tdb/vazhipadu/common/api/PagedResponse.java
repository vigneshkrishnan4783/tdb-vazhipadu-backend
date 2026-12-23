package com.tdb.vazhipadu.common.api;

import com.fasterxml.jackson.annotation.JsonInclude;
import java.util.List;

/**
 * Standard paginated envelope supporting both offset (page/size) and keyset (cursor) traversal.
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record PagedResponse<T>(
        List<T> items,
        Integer page,
        int size,
        Long totalElements,
        Integer totalPages,
        boolean hasNext,
        boolean hasPrevious,
        String nextCursor
) {

    public static <T> PagedResponse<T> ofOffset(
            List<T> items,
            int page,
            int size,
            long totalElements,
            int totalPages,
            boolean hasNext,
            boolean hasPrevious,
            String nextCursor
    ) {
        return new PagedResponse<>(
                List.copyOf(items),
                page,
                size,
                totalElements,
                totalPages,
                hasNext,
                hasPrevious,
                nextCursor
        );
    }

    public static <T> PagedResponse<T> ofCursor(
            List<T> items,
            int size,
            boolean hasNext,
            String nextCursor
    ) {
        return new PagedResponse<>(
                List.copyOf(items),
                null,
                size,
                null,
                null,
                hasNext,
                true,
                nextCursor
        );
    }
}
