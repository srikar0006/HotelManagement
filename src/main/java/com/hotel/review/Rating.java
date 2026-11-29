package com.hotel.review;

import com.hotel.common.DomainException;

/**
 * A star rating from 1 (poor) to 5 (excellent).
 */
public record Rating(int stars) {

    public Rating {
        // Invariant: a rating is always 1-5 stars
        if (stars < 1 || stars > 5) {
            throw new DomainException("Rating must be 1-5 stars, got " + stars);
        }
    }

    public static Rating of(int stars) {
        return new Rating(stars);
    }
}
