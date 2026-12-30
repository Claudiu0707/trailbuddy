package ro.trailbuddy.dto;

import org.springframework.data.domain.Page;

import java.util.List;

public record PageDto<T>(List<T> items, int page, int size, long total, boolean hasMore) {
    public static <T> PageDto<T> of(Page<?> page, List<T> items) {
        return new PageDto<>(items, page.getNumber(), page.getSize(), page.getTotalElements(), page.hasNext());
    }
}
