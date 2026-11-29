package com.hotel.room;

/**
 * The kind of room, with how many people it sleeps.
 * Prices are NOT stored here: they belong to the pricing package so they can change independently.
 */
public enum RoomType {

    SINGLE(1, 2, false),
    DOUBLE(2, 3, true),
    SUITE(2, 4, true);

    /** Guests included in the base price; each extra adult costs more. */
    private final int baseOccupancy;
    /** Most guests the room can ever hold (without an extra bed). */
    private final int maxOccupancy;
    /** Whether one extra bed may be added. */
    private final boolean extraBedAllowed;

    RoomType(int baseOccupancy, int maxOccupancy, boolean extraBedAllowed) {
        this.baseOccupancy = baseOccupancy;
        this.maxOccupancy = maxOccupancy;
        this.extraBedAllowed = extraBedAllowed;
    }

    public int baseOccupancy() {
        return baseOccupancy;
    }

    public int maxOccupancy() {
        return maxOccupancy;
    }

    public boolean extraBedAllowed() {
        return extraBedAllowed;
    }
}
