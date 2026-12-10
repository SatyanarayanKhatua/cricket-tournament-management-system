package com.cricket.tournament.util;

import java.util.List;

import org.springframework.http.ResponseEntity;

/**
 * Optional pagination for list endpoints. Without page/size every item is
 * returned (so existing clients keep working); with them, a slice is returned
 * and X-Total-Count carries the full size.
 */
public final class PageUtil {

    public static final int MAX_SIZE = 200;

    private PageUtil() {
    }

    public static <T> ResponseEntity<List<T>> respond(
            List<T> all, Integer page, Integer size) {

        if (page == null && size == null) {
            return ResponseEntity.ok()
                    .header("X-Total-Count", String.valueOf(all.size()))
                    .body(all);
        }

        int p = Math.max(page == null ? 0 : page, 0);
        int s = Math.min(Math.max(size == null ? 20 : size, 1), MAX_SIZE);
        int from = (int) Math.min((long) p * s, all.size());
        int to = Math.min(from + s, all.size());

        return ResponseEntity.ok()
                .header("X-Total-Count", String.valueOf(all.size()))
                .header("X-Page", String.valueOf(p))
                .header("X-Page-Size", String.valueOf(s))
                .body(all.subList(from, to));
    }
}
