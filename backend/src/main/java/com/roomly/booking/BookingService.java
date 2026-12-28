package com.roomly.booking;

import com.roomly.booking.dto.AvailabilityResponse;
import com.roomly.booking.dto.BookingResponse;
import com.roomly.booking.dto.CreateBookingRequest;
import com.roomly.booking.dto.RoomAvailabilityResponse;
import com.roomly.booking.dto.TimeSlotResponse;
import com.roomly.common.ApiException;
import com.roomly.room.Room;
import com.roomly.room.RoomNotFoundException;
import com.roomly.room.RoomRepository;
import com.roomly.room.dto.RoomResponse;
import java.time.Clock;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class BookingService {

    private final BookingRepository bookingRepository;
    private final RoomRepository roomRepository;
    private final Clock clock;

    public BookingService(BookingRepository bookingRepository, RoomRepository roomRepository, Clock clock) {
        this.bookingRepository = bookingRepository;
        this.roomRepository = roomRepository;
        this.clock = clock;
    }

    @Transactional
    public BookingResponse create(CreateBookingRequest request) {
        validateBookingTime(request.startTime(), request.endTime());
        Room room = roomRepository.findByIdForUpdate(request.roomId()).orElseThrow(RoomNotFoundException::new);
        if (!room.isActive()) {
            throw new RoomInactiveException();
        }
        if (request.attendees() > room.getCapacity()) {
            throw new AttendeesExceedCapacityException();
        }
        List<Booking> conflicts = bookingRepository.findOverlapping(
                List.of(room.getId()), BookingStatus.CONFIRMED, request.startTime(), request.endTime());
        if (!conflicts.isEmpty()) {
            List<TimeSlotResponse> slots = conflicts.stream()
                    .map(booking -> new TimeSlotResponse(booking.getStartTime(), booking.getEndTime()))
                    .toList();
            throw new BookingConflictException(slots);
        }
        Booking booking = Booking.create(
                room.getId(),
                request.booker(),
                request.purpose(),
                request.attendees(),
                request.startTime(),
                request.endTime(),
                LocalDateTime.now(clock).truncatedTo(ChronoUnit.SECONDS));
        return BookingResponse.from(bookingRepository.save(booking), room.getName());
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
        validateAvailabilityRange(start, end);
        if (minCapacity != null && minCapacity < 1) {
            throw new ApiException(
                    HttpStatus.BAD_REQUEST, "VALIDATION_FAILED", "最低参会人数必须为正整数");
        }
        int minimum = minCapacity == null ? 1 : minCapacity;
        List<Room> candidateRooms = roomRepository
                .findByActiveTrueAndCapacityGreaterThanEqualOrderByIdAsc(minimum);
        Map<Long, List<TimeSlotResponse>> conflictsByRoom = findConfirmedConflicts(candidateRooms, start, end);

        List<RoomAvailabilityResponse> rooms = candidateRooms.stream()
                .map(room -> {
                    List<TimeSlotResponse> conflicts =
                            conflictsByRoom.getOrDefault(room.getId(), List.of());
                    return new RoomAvailabilityResponse(
                            RoomResponse.from(room), conflicts.isEmpty(), conflicts);
                })
                .toList();
        return new AvailabilityResponse(start, end, rooms);
    }

    private void validateBookingTime(LocalDateTime start, LocalDateTime end) {
        if (!start.isBefore(end)) {
            throw new InvalidBookingTimeException("开始时间必须早于结束时间");
        }
        if (!start.toLocalDate().equals(end.toLocalDate())) {
            throw new InvalidBookingTimeException("开始与结束必须在同一自然日内");
        }
        Duration duration = Duration.between(start, end);
        if (duration.compareTo(Duration.ofMinutes(BookingRules.MIN_DURATION_MINUTES)) < 0) {
            throw new InvalidBookingTimeException("预约时长不能少于 15 分钟");
        }
        if (duration.compareTo(Duration.ofMinutes(BookingRules.MAX_DURATION_MINUTES)) > 0) {
            throw new InvalidBookingTimeException("预约时长不能超过 4 小时");
        }
        if (!isOnGrid(start)) {
            throw new InvalidBookingTimeException("开始时间必须落在 15 分钟格点上");
        }
        if (!isOnGrid(end)) {
            throw new InvalidBookingTimeException("结束时间必须落在 15 分钟格点上");
        }
        if (start.toLocalTime().isBefore(BookingRules.OPENING_START)
                || end.toLocalTime().isAfter(BookingRules.OPENING_END)) {
            throw new InvalidBookingTimeException("预约时间必须在营业时段 08:00–20:00 内");
        }
        LocalDateTime now = LocalDateTime.now(clock);
        if (!start.isAfter(now)) {
            throw new InvalidBookingTimeException("开始时间必须晚于当前时刻");
        }
        if (start.toLocalDate().isAfter(now.toLocalDate().plusDays(BookingRules.MAX_ADVANCE_DAYS))) {
            throw new InvalidBookingTimeException("最多提前 30 天预约");
        }
    }

    private boolean isOnGrid(LocalDateTime time) {
        return time.getSecond() == 0
                && time.getNano() == 0
                && time.getMinute() % BookingRules.SLOT_MINUTES == 0;
    }

    private void validateAvailabilityRange(LocalDateTime start, LocalDateTime end) {
        if (!start.isBefore(end)) {
            throw new InvalidBookingTimeException("开始时间必须早于结束时间");
        }
        if (!start.toLocalDate().equals(end.toLocalDate())) {
            throw new InvalidBookingTimeException("开始与结束必须在同一自然日内");
        }
        if (Duration.between(start, end).compareTo(Duration.ofHours(24)) > 0) {
            throw new InvalidBookingTimeException("查询区间不能超过 24 小时");
        }
    }

    private Map<Long, List<TimeSlotResponse>> findConfirmedConflicts(
            List<Room> rooms, LocalDateTime start, LocalDateTime end) {
        if (rooms.isEmpty()) {
            return Map.of();
        }
        List<Long> roomIds = rooms.stream().map(Room::getId).toList();
        return bookingRepository
                .findOverlapping(roomIds, BookingStatus.CONFIRMED, start, end)
                .stream()
                .collect(Collectors.groupingBy(
                        Booking::getRoomId,
                        LinkedHashMap::new,
                        Collectors.mapping(
                                booking -> new TimeSlotResponse(
                                        booking.getStartTime(), booking.getEndTime()),
                                Collectors.toList())));
    }
}
