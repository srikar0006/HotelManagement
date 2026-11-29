package com.hotel.pricing.tax;

import com.hotel.common.Money;
import com.hotel.common.Percentage;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** Tests GST slabs at the ₹7,500 boundary and how a stay's discount is shared between nights. */
class GstSlabTest {

    private final GstSlabPolicy gst = new GstSlabPolicy();

    @Test
    void exactly7500IsTaxedAt12Percent() {
        assertEquals(Percentage.of(12), gst.rateFor(Money.rupees(7_500)));
        assertEquals(Money.rupees(900), gst.taxForNight(Money.rupees(7_500)));
    }

    @Test
    void oneRupeeMoreIsTaxedAt18Percent() {
        assertEquals(Percentage.of(18), gst.rateFor(Money.rupees(7_501)));
        assertEquals(Money.ofPaise(135_018), gst.taxForNight(Money.rupees(7_501))); // ₹1,350.18
    }

    @Test
    void onePaisaAboveLimitIs18Percent() {
        assertEquals(Percentage.of(18), gst.rateFor(Money.ofPaise(750_001)));
    }

    @Test
    void slabIsDecidedOnDiscountedNightlyPrice() {
        // Two nights at ₹8,000 with ₹1,000 total discount -> ₹7,500 each -> 12% each = ₹1,800.
        Money tax = gst.taxForStay(List.of(Money.rupees(8_000), Money.rupees(8_000)), Money.rupees(1_000));
        assertEquals(Money.rupees(1_800), tax);
    }

    @Test
    void discountIsSharedInProportionAndAddsUpExactly() {
        List<Money> nights = TaxPolicy.discountedNights(
                List.of(Money.rupees(3_000), Money.rupees(1_000)), Money.rupees(100));
        assertEquals(List.of(Money.rupees(2_925), Money.rupees(975)), nights);

        // An awkward amount: shares still add up to the full discount, no paisa lost.
        List<Money> odd = TaxPolicy.discountedNights(
                List.of(Money.ofPaise(100), Money.ofPaise(100), Money.ofPaise(100)), Money.ofPaise(100));
        long left = odd.stream().mapToLong(Money::paise).sum();
        assertEquals(200, left);
    }
}
