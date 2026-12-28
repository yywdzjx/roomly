package com.roomly.booking.dto;

import com.roomly.room.dto.RoomResponse;
import java.util.List;

public record RoomAvailabilityResponse(
        RoomResponse room,
        boolean available,
        List<TimeSlotResponse> conflicts) {
}
