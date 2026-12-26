package com.atharva.frontline.util;

import com.atharva.frontline.dto.response.PageResponse;
import com.atharva.frontline.exception.InvalidRequestException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;

import java.util.Set;

public final class Paging {
    private Paging() {}

    public static PageRequest request(int page, int size, String field, String direction, Set<String> allowedFields) {
        if (page < 0 || size < 1 || size > 100 || (long) page * size > Integer.MAX_VALUE) {
            throw new InvalidRequestException("Page must be nonnegative and size must be between 1 and 100");
        }
        if (!allowedFields.contains(field) || (!"asc".equalsIgnoreCase(direction) && !"desc".equalsIgnoreCase(direction))) {
            throw new InvalidRequestException("Unsupported sort field or direction");
        }
        Sort sort = Sort.by(Sort.Direction.fromString(direction), field);
        if (!"id".equals(field)) {
            sort = sort.and(Sort.by("id"));
        }
        return PageRequest.of(page, size, sort);
    }

    public static <T> PageResponse<T> response(Page<T> page) {
        return new PageResponse<>(page.getContent(), page.getNumber(), page.getSize(),
                page.getTotalElements(), page.getTotalPages(), page.isLast());
    }
}
