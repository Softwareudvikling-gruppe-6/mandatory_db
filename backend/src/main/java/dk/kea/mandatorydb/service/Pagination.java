package dk.kea.mandatorydb.service;

import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

/** Validates pagination before constructing a database query. */
public final class Pagination {
    private Pagination() {
    }

    public static PageRequest of(final int page, final int size) {
        if (page < 0 || size < 1 || size > 100 || (long) page * size > Integer.MAX_VALUE) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid pagination: page must be non-negative and size must be between 1 and 100");
        }
        return PageRequest.of(page, size);
    }
}
