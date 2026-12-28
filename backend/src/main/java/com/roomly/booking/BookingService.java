package com.roomly.booking;

import com.roomly.booking.dto.AvailabilityResponse;
import com.roomly.booking.dto.BookingResponse;
import com.roomly.booking.dto.RoomAvailabilityResponse;
import com.roomly.room.Room;
import com.roomly.room.RoomNotFoundException;
import com.roomly.room.RoomRepository;
import com.roomly.room.dto.RoomResponse;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class BookingService {

    private final BookingRepository bookingRepository;
    private final RoomRepository roomRepository;

    public BookingService(BookingRepository bookingRepository, RoomRepository roomRepository) {
        this.bookingRepository = bookingRepository;
        this.roomRepository = roomRepository;
    }

    @Transactional(readOnly = true)
    public List<BookingResponse> listByRoomAndDate(Long roomId, LocalDate date) {
        Room room = roomRepository.findById(roomId).orElseThrow(RoomNotFoundException::new);
        LocalDateTime from = date.atStartOfDay();
        LocalDateTime to = date.plusDays(1).atStartOfDay();
        return bookingRepository
                .findByRoomIdAndStartTimeGreaterThanEqualAndStartTimeLessThanOrderByStartTimeAscIdAsc(
                        roomId, from, to)
                .stream()
                .map(booking -> BookingResponse.from(booking, room.getName()))
                .toList();
    }

    @Transactional(readOnly = true)
    public AvailabilityResponse availability(LocalDateTime start, LocalDateTime end, Integer minCapacity) {
        int minimum = minCapacity == null ? 1 : minCapacity;
        List<RoomAvailabilityResponse> rooms = roomRepository
                .findByActiveTrueAndCapacityGreaterThanEqualOrderByIdAsc(minimum)
                .stream()
                .map(room -> new RoomAvailabilityResponse(RoomResponse.from(room), true, List.of()))
                .toList();
        return new AvailabilityResponse(start, end, rooms);
    }
}
