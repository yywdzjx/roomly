package com.roomly.booking.dto;

import java.time.LocalDateTime;
import java.util.List;

public record AvailabilityResponse(
        LocalDateTime start,
        LocalDateTime end,
        List<RoomAvailabilityResponse> rooms) {
}
