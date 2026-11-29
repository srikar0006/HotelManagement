package com.hotel.app;

import com.hotel.common.Money;
import com.hotel.guest.Email;
import com.hotel.guest.Guest;
import com.hotel.guest.GuestId;
import com.hotel.guest.GuestRepository;
import com.hotel.guest.IdProof;
import com.hotel.guest.LoyaltyTier;
import com.hotel.guest.PhoneNumber;
import com.hotel.pricing.discount.Coupon;
import com.hotel.pricing.discount.CouponRepository;
import com.hotel.room.Amenity;
import com.hotel.room.Room;
import com.hotel.room.RoomId;
import com.hotel.room.RoomNumber;
import com.hotel.room.RoomRepository;
import com.hotel.room.RoomType;

import java.time.Clock;
import java.time.LocalDate;
import java.util.EnumSet;
import java.util.Set;

/**
 * Demo data: 36 rooms on 5 floors, 5 guests (one blacklisted) and 2 coupons.
 * Used by both HotelApp and the Spring HotelConfig. Missing rooms are added; guests only into empty storage.
 */
public final class SeedData {

    private SeedData() {
    }

    public static void seedIfEmpty(RoomRepository rooms, GuestRepository guests, CouponRepository coupons, Clock clock) {
        seedRooms(rooms);
        if (guests.findAll().isEmpty()) {
            seedGuests(guests, clock);
        }
        coupons.save(Coupon.create("WELCOME500", Money.rupees(500), Money.rupees(3_000), LocalDate.of(2027, 12, 31)));
        coupons.save(Coupon.create("FESTIVE1000", Money.rupees(1_000), Money.rupees(10_000), LocalDate.of(2027, 1, 31)));
    }

    /**
     * 36 rooms on 5 floors: 12 SINGLE, 18 DOUBLE, 6 SUITE.
     *   Floor 1: 101-108 single        Floor 2: 201-204 single, 205-208 double
     *   Floor 3: 301-308 double        Floor 4: 401-406 double (sea view), 407-408 suite
     *   Floor 5: 501-504 suite (penthouse floor)
     */
    private static void seedRooms(RoomRepository rooms) {
        Set<Amenity> basic = EnumSet.of(Amenity.WIFI, Amenity.AIR_CONDITIONING, Amenity.TV);
        Set<Amenity> comfort = EnumSet.of(Amenity.WIFI, Amenity.AIR_CONDITIONING, Amenity.TV, Amenity.MINIBAR);
        Set<Amenity> view = EnumSet.of(Amenity.WIFI, Amenity.AIR_CONDITIONING, Amenity.TV, Amenity.MINIBAR,
                Amenity.BALCONY, Amenity.SEA_VIEW);
        Set<Amenity> luxury = EnumSet.allOf(Amenity.class);

        addRooms(rooms, 101, 108, RoomType.SINGLE, basic);
        addRooms(rooms, 201, 204, RoomType.SINGLE, comfort);
        addRooms(rooms, 205, 208, RoomType.DOUBLE, comfort);
        addRooms(rooms, 301, 308, RoomType.DOUBLE, comfort);
        addRooms(rooms, 401, 406, RoomType.DOUBLE, view);
        addRooms(rooms, 407, 408, RoomType.SUITE, luxury);
        addRooms(rooms, 501, 504, RoomType.SUITE, luxury);
    }

    /** Adds rooms first..last, skipping numbers that already exist (so an old database just gains the new rooms). */
    private static void addRooms(RoomRepository rooms, int first, int last, RoomType type, Set<Amenity> amenities) {
        for (int number = first; number <= last; number++) {
            if (rooms.findByNumber(RoomNumber.of(number)).isEmpty()) {
                rooms.save(new Room(RoomId.of("R" + number), RoomNumber.of(number), type, amenities));
            }
        }
    }

    private static void seedGuests(GuestRepository guests, Clock clock) {
        addGuest(guests, clock, "G-1001", "Asha Rao", "asha.rao@example.com", "9876543210",
                LocalDate.of(1992, 4, 12), IdProof.of(IdProof.Type.AADHAAR, "234567890123"), LoyaltyTier.NONE);
        addGuest(guests, clock, "G-1002", "Ravi Kumar", "ravi.kumar@example.com", "9845012345",
                LocalDate.of(1985, 9, 3), IdProof.of(IdProof.Type.PASSPORT, "K1234567"), LoyaltyTier.SILVER);
        addGuest(guests, clock, "G-1003", "Meera Iyer", "meera.iyer@example.com", "9900112233",
                LocalDate.of(1978, 1, 20), IdProof.of(IdProof.Type.AADHAAR, "345678901234"), LoyaltyTier.GOLD);
        addGuest(guests, clock, "G-1004", "Vikram Singh", "vikram.singh@example.com", "9812345678",
                LocalDate.of(1969, 11, 30), IdProof.of(IdProof.Type.PASSPORT, "M7654321"), LoyaltyTier.PLATINUM);
        Guest sunil = addGuest(guests, clock, "G-1005", "Sunil Das", "sunil.das@example.com", "9798989898",
                LocalDate.of(1990, 6, 6), IdProof.of(IdProof.Type.VOTER_ID, "ABC1234567"), LoyaltyTier.NONE);
        sunil.blacklist("Unpaid bill from a previous stay");
        guests.save(sunil);
    }

    private static Guest addGuest(GuestRepository guests, Clock clock, String id, String name, String email,
                                  String phone, LocalDate born, IdProof proof, LoyaltyTier tier) {
        Guest guest = Guest.register(GuestId.of(id), name, Email.of(email), PhoneNumber.of(phone), born, proof, clock);
        if (tier != LoyaltyTier.NONE) {
            guest.upgradeTier(tier);
        }
        guests.save(guest);
        return guest;
    }
}
