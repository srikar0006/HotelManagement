package com.hotel.infrastructure.memory;

import com.hotel.pricing.discount.Coupon;
import com.hotel.pricing.discount.CouponRepository;

import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Keeps coupons in a thread-safe map keyed by upper-case code.
 */
public final class InMemoryCouponRepository implements CouponRepository {

    private final Map<String, Coupon> coupons = new ConcurrentHashMap<>();

    @Override
    public void save(Coupon coupon) {
        coupons.put(coupon.code(), coupon);
    }

    @Override
    public Optional<Coupon> findByCode(String code) {
        return Optional.ofNullable(coupons.get(code.trim().toUpperCase(Locale.ROOT)));
    }

    @Override
    public List<Coupon> findAll() {
        return coupons.values().stream().sorted(Comparator.comparing(Coupon::code)).toList();
    }
}
