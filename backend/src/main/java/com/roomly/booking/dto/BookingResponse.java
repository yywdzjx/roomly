package com.roomly.booking.dto;

import com.roomly.booking.Booking;
import com.roomly.booking.BookingStatus;
import java.time.LocalDateTime;

public record BookingResponse(
        Long id,
        Long roomId,
        String roomName,
        String booker,
        String purpose,
        int attendees,
        LocalDateTime startTime,
        LocalDateTime endTime,
        BookingStatus status,
        LocalDateTime createdAt,
        LocalDateTime cancelledAt) {

    public static BookingResponse from(Booking booking, String roomName) {
        return new BookingResponse(
                booking.getId(),
                booking.getRoomId(),
                roomName,
                booking.getBooker(),
                booking.getPurpose(),
                booking.getAttendees(),
                booking.getStartTime(),
                booking.getEndTime(),
                booking.getStatus(),
                booking.getCreatedAt(),
                booking.getCancelledAt());
    }
}
