package com.roomly.booking.dto;

import java.time.LocalDateTime;

public record TimeSlotResponse(
        LocalDateTime startTime,
        LocalDateTime endTime) {
}
