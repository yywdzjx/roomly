package com.roomly.booking.dto;

import java.time.LocalDateTime;

public record CreateBookingRequest(
        Long roomId,
        String booker,
        String purpose,
        Integer attendees,
        LocalDateTime startTime,
        LocalDateTime endTime) {
}
