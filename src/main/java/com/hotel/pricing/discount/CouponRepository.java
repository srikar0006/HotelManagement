package com.hotel.pricing.discount;

import java.util.List;
import java.util.Optional;

/**
 * Port for storing and finding coupons by their code.
 */
public interface CouponRepository {

    void save(Coupon coupon);

    /** Finds a coupon by code, ignoring upper/lower case. */
    Optional<Coupon> findByCode(String code);

    List<Coupon> findAll();
}
