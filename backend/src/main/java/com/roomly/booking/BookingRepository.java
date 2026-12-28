package com.roomly.booking;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface BookingRepository extends JpaRepository<Booking, Long> {

    List<Booking> findByRoomIdAndStartTimeGreaterThanEqualAndStartTimeLessThanOrderByStartTimeAscIdAsc(
            Long roomId, LocalDateTime from, LocalDateTime to);

    @Query("""
            select b from Booking b
            where b.roomId in :roomIds
              and b.status = :status
              and b.startTime < :end
              and b.endTime > :start
            order by b.startTime asc, b.id asc
            """)
    List<Booking> findOverlapping(
            @Param("roomIds") Collection<Long> roomIds,
            @Param("status") BookingStatus status,
            @Param("start") LocalDateTime start,
            @Param("end") LocalDateTime end);
}
