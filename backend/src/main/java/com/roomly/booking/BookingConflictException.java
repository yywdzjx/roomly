package com.roomly.booking;

import com.roomly.booking.dto.TimeSlotResponse;
import com.roomly.common.ApiException;
import java.util.List;
import java.util.Map;
import org.springframework.http.HttpStatus;

public class BookingConflictException extends ApiException {

    private final List<TimeSlotResponse> conflicts;

    public BookingConflictException(List<TimeSlotResponse> conflicts) {
        super(HttpStatus.CONFLICT, "BOOKING_CONFLICT", "所选时间段与已有预约冲突");
        this.conflicts = List.copyOf(conflicts);
    }

    @Override
    public Map<String, Object> getExtensions() {
        return Map.of("conflicts", conflicts);
    }
}
