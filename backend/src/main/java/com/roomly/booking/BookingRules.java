package com.roomly.booking;

import java.time.LocalTime;

public final class BookingRules {

    public static final int SLOT_MINUTES = 15;
    public static final int MIN_DURATION_MINUTES = 15;
    public static final int MAX_DURATION_MINUTES = 240;
    public static final LocalTime OPENING_START = LocalTime.of(8, 0);
    public static final LocalTime OPENING_END = LocalTime.of(20, 0);
    public static final int MAX_ADVANCE_DAYS = 30;

    private BookingRules() {
    }
}
