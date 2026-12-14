package com.mealrelay.common.dto;

import java.util.List;
import org.springframework.data.domain.Page;

/**
 * Bounded pagination envelope for list APIs.
 *
 * @param <T> item DTO type
 */
public record PageResponse<T>(
        List<T> content,
        int page,
        int size,
        long totalElements,
        int totalPages,
        boolean last
) {

    public static <T> PageResponse<T> from(Page<T> page) {
        return new PageResponse<>(
                page.getContent(),
                page.getNumber(),
                page.getSize(),
                page.getTotalElements(),
                page.getTotalPages(),
                page.isLast()
        );
    }
}
