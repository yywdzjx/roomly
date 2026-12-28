package com.roomly.booking;

import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.sql.PreparedStatement;
import java.sql.Statement;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class BookingApiTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JdbcTemplate jdbc;

    @BeforeEach
    void cleanDatabase() {
        jdbc.update("DELETE FROM booking");
        jdbc.update("DELETE FROM room");
    }

    @Test
    void listsAllBookingsOfRoomOnDateOrderedByStartTimeThenId() throws Exception {
        long roomId = insertRoom("3F-301", 8, "3F 东侧", "靠窗，有白板", true);
        long cancelled = insertBooking(roomId, "王芳", "周会", 4,
                "2026-12-29T09:00:00", "2026-12-29T10:00:00", "CANCELLED",
                "2026-12-19T10:00:00", "2026-12-19T12:00:00");
        long firstAtEleven = insertBooking(roomId, "李雷", "一对一", 2,
                "2026-12-29T11:00:00", "2026-12-29T12:00:00", "CONFIRMED",
                "2026-12-19T11:00:00", null);
        long secondAtEleven = insertBooking(roomId, "韩梅梅", "面试", 2,
                "2026-12-29T11:00:00", "2026-12-29T12:00:00", "CONFIRMED",
                "2026-12-19T11:30:00", null);
        long afternoon = insertBooking(roomId, "张伟", "项目评审", 6,
                "2026-12-29T14:00:00", "2026-12-29T15:00:00", "CONFIRMED",
                "2026-12-20T10:00:00", null);

        mockMvc.perform(get("/api/rooms/{id}/bookings", roomId).param("date", "2026-12-29"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(4)))
                .andExpect(jsonPath("$[0].id").value(cancelled))
                .andExpect(jsonPath("$[0].roomId").value(roomId))
                .andExpect(jsonPath("$[0].roomName").value("3F-301"))
                .andExpect(jsonPath("$[0].booker").value("王芳"))
                .andExpect(jsonPath("$[0].purpose").value("周会"))
                .andExpect(jsonPath("$[0].attendees").value(4))
                .andExpect(jsonPath("$[0].startTime").value("2026-12-29T09:00:00"))
                .andExpect(jsonPath("$[0].endTime").value("2026-12-29T10:00:00"))
                .andExpect(jsonPath("$[0].status").value("CANCELLED"))
                .andExpect(jsonPath("$[0].createdAt").value("2026-12-19T10:00:00"))
                .andExpect(jsonPath("$[0].cancelledAt").value("2026-12-19T12:00:00"))
                .andExpect(jsonPath("$[1].id").value(firstAtEleven))
                .andExpect(jsonPath("$[1].status").value("CONFIRMED"))
                .andExpect(jsonPath("$[2].id").value(secondAtEleven))
                .andExpect(jsonPath("$[2].cancelledAt").value(nullValue()))
                .andExpect(jsonPath("$[3].id").value(afternoon));
    }

    @Test
    void returnsOnlyBookingsOfRequestedRoomAndDate() throws Exception {
        long roomId = insertRoom("3F-301", 8, "3F 东侧", null, true);
        long otherRoomId = insertRoom("3F-302", 4, "3F 东侧", null, true);
        long target = insertBooking(roomId, "王芳", "周会", 4,
                "2026-12-29T09:00:00", "2026-12-29T10:00:00", "CONFIRMED",
                "2026-12-19T10:00:00", null);
        insertBooking(roomId, "李雷", "前一天的会", 4,
                "2026-12-28T09:00:00", "2026-12-28T10:00:00", "CONFIRMED",
                "2026-12-19T10:00:00", null);
        insertBooking(roomId, "李雷", "后一天的会", 4,
                "2026-12-30T09:00:00", "2026-12-30T10:00:00", "CONFIRMED",
                "2026-12-19T10:00:00", null);
        insertBooking(otherRoomId, "张伟", "别的会议室", 2,
                "2026-12-29T09:00:00", "2026-12-29T10:00:00", "CONFIRMED",
                "2026-12-19T10:00:00", null);

        mockMvc.perform(get("/api/rooms/{id}/bookings", roomId).param("date", "2026-12-29"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].id").value(target))
                .andExpect(jsonPath("$[0].purpose").value("周会"));
    }

    @Test
    void includesHistoricalBookingsOfInactiveRoom() throws Exception {
        long roomId = insertRoom("5F-501", 12, "5F 中庭", null, false);
        long booking = insertBooking(roomId, "王芳", "复盘会", 6,
                "2026-12-20T14:00:00", "2026-12-20T16:00:00", "CONFIRMED",
                "2026-12-19T09:00:00", null);

        mockMvc.perform(get("/api/rooms/{id}/bookings", roomId).param("date", "2026-12-20"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].id").value(booking))
                .andExpect(jsonPath("$[0].roomName").value("5F-501"));
    }

    @Test
    void returnsProblemDetailWhenRoomMissing() throws Exception {
        mockMvc.perform(get("/api/rooms/{id}/bookings", 999999).param("date", "2026-12-29"))
                .andExpect(status().isNotFound())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.code").value("ROOM_NOT_FOUND"))
                .andExpect(jsonPath("$.detail").value("会议室不存在"))
                .andExpect(jsonPath("$.instance").value("/api/rooms/999999/bookings"));
    }

    @Test
    void rejectsMissingDate() throws Exception {
        long roomId = insertRoom("3F-301", 8, "3F 东侧", null, true);

        mockMvc.perform(get("/api/rooms/{id}/bookings", roomId))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
                .andExpect(jsonPath("$.detail").value("缺少必填参数 date"))
                .andExpect(jsonPath("$.instance").value("/api/rooms/" + roomId + "/bookings"));
    }

    @Test
    void rejectsMalformedDate() throws Exception {
        long roomId = insertRoom("3F-301", 8, "3F 东侧", null, true);

        for (String date : new String[] {"2026-13-40", "2026/12/29", "not-a-date"}) {
            mockMvc.perform(get("/api/rooms/{id}/bookings", roomId).param("date", date))
                    .andExpect(status().isBadRequest())
                    .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                    .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
                    .andExpect(jsonPath("$.instance").value("/api/rooms/" + roomId + "/bookings"));
        }
    }

    @Test
    void listsActiveRoomsMeetingMinCapacityForFreeSlot() throws Exception {
        insertRoom("2F-201", 2, "2F 西侧", null, true);
        long small = insertRoom("3F-302", 4, "3F 东侧", null, true);
        long medium = insertRoom("3F-301", 8, "3F 东侧", "靠窗，有白板", true);
        insertRoom("5F-501", 12, "5F 中庭", null, false);

        mockMvc.perform(get("/api/rooms/availability")
                        .param("start", "2026-12-29T09:00:00")
                        .param("end", "2026-12-29T10:00:00")
                        .param("minCapacity", "4"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.start").value("2026-12-29T09:00:00"))
                .andExpect(jsonPath("$.end").value("2026-12-29T10:00:00"))
                .andExpect(jsonPath("$.rooms", hasSize(2)))
                .andExpect(jsonPath("$.rooms[0].room.id").value(small))
                .andExpect(jsonPath("$.rooms[0].room.name").value("3F-302"))
                .andExpect(jsonPath("$.rooms[0].room.capacity").value(4))
                .andExpect(jsonPath("$.rooms[0].room.location").value("3F 东侧"))
                .andExpect(jsonPath("$.rooms[0].room.description").value(nullValue()))
                .andExpect(jsonPath("$.rooms[0].room.active").value(true))
                .andExpect(jsonPath("$.rooms[0].available").value(true))
                .andExpect(jsonPath("$.rooms[0].conflicts", hasSize(0)))
                .andExpect(jsonPath("$.rooms[1].room.id").value(medium))
                .andExpect(jsonPath("$.rooms[1].room.name").value("3F-301"))
                .andExpect(jsonPath("$.rooms[1].room.capacity").value(8))
                .andExpect(jsonPath("$.rooms[1].available").value(true))
                .andExpect(jsonPath("$.rooms[1].conflicts", hasSize(0)));
    }

    @Test
    void defaultsMinCapacityToOneWhenOmitted() throws Exception {
        long onePerson = insertRoom("A-101", 1, "1F 大厅", null, true);
        long twelve = insertRoom("5F-501", 12, "5F 中庭", null, true);

        mockMvc.perform(get("/api/rooms/availability")
                        .param("start", "2026-12-29T09:00:00")
                        .param("end", "2026-12-29T10:00:00"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.rooms", hasSize(2)))
                .andExpect(jsonPath("$.rooms[0].room.id").value(onePerson))
                .andExpect(jsonPath("$.rooms[1].room.id").value(twelve));
    }

    @Test
    void reportsOverlappingConfirmedBookingAsConflict() throws Exception {
        long conflicted = insertRoom("3F-301", 8, "3F 东侧", null, true);
        long free = insertRoom("3F-302", 4, "3F 东侧", null, true);
        insertBooking(conflicted, "王芳", "周会", 6,
                "2026-12-29T09:30:00", "2026-12-29T10:30:00", "CONFIRMED",
                "2026-12-19T10:00:00", null);

        mockMvc.perform(get("/api/rooms/availability")
                        .param("start", "2026-12-29T09:00:00")
                        .param("end", "2026-12-29T10:00:00"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.rooms", hasSize(2)))
                .andExpect(jsonPath("$.rooms[0].room.id").value(conflicted))
                .andExpect(jsonPath("$.rooms[0].available").value(false))
                .andExpect(jsonPath("$.rooms[0].conflicts", hasSize(1)))
                .andExpect(jsonPath("$.rooms[0].conflicts[0].startTime").value("2026-12-29T09:30:00"))
                .andExpect(jsonPath("$.rooms[0].conflicts[0].endTime").value("2026-12-29T10:30:00"))
                .andExpect(jsonPath("$.rooms[1].room.id").value(free))
                .andExpect(jsonPath("$.rooms[1].available").value(true))
                .andExpect(jsonPath("$.rooms[1].conflicts", hasSize(0)));
    }

    @Test
    void ignoresCancelledBookingsWhenCheckingAvailability() throws Exception {
        long room = insertRoom("3F-301", 8, "3F 东侧", null, true);
        insertBooking(room, "王芳", "周会", 6,
                "2026-12-29T09:00:00", "2026-12-29T10:00:00", "CANCELLED",
                "2026-12-19T10:00:00", "2026-12-19T12:00:00");

        mockMvc.perform(get("/api/rooms/availability")
                        .param("start", "2026-12-29T09:00:00")
                        .param("end", "2026-12-29T10:00:00"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.rooms", hasSize(1)))
                .andExpect(jsonPath("$.rooms[0].available").value(true))
                .andExpect(jsonPath("$.rooms[0].conflicts", hasSize(0)));
    }

    @Test
    void treatsBackToBackBookingsAsNoConflict() throws Exception {
        long before = insertRoom("3F-301", 8, "3F 东侧", null, true);
        long after = insertRoom("3F-302", 4, "3F 东侧", null, true);
        insertBooking(before, "王芳", "早会", 4,
                "2026-12-29T08:00:00", "2026-12-29T09:00:00", "CONFIRMED",
                "2026-12-19T10:00:00", null);
        insertBooking(after, "李雷", "复盘", 2,
                "2026-12-29T10:00:00", "2026-12-29T11:00:00", "CONFIRMED",
                "2026-12-19T10:00:00", null);

        mockMvc.perform(get("/api/rooms/availability")
                        .param("start", "2026-12-29T09:00:00")
                        .param("end", "2026-12-29T10:00:00"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.rooms", hasSize(2)))
                .andExpect(jsonPath("$.rooms[0].available").value(true))
                .andExpect(jsonPath("$.rooms[0].conflicts", hasSize(0)))
                .andExpect(jsonPath("$.rooms[1].available").value(true))
                .andExpect(jsonPath("$.rooms[1].conflicts", hasSize(0)));
    }

    @Test
    void listsAllOverlappingConfirmedBookingsInStartOrder() throws Exception {
        long room = insertRoom("3F-301", 8, "3F 东侧", null, true);
        insertBooking(room, "李雷", "十点半", 2,
                "2026-12-29T10:30:00", "2026-12-29T11:30:00", "CONFIRMED",
                "2026-12-19T10:00:00", null);
        insertBooking(room, "张伟", "八点半", 4,
                "2026-12-29T08:30:00", "2026-12-29T09:30:00", "CONFIRMED",
                "2026-12-19T10:00:00", null);
        insertBooking(room, "王芳", "九点半", 4,
                "2026-12-29T09:30:00", "2026-12-29T10:00:00", "CONFIRMED",
                "2026-12-19T10:00:00", null);
        insertBooking(room, "韩梅梅", "七点到八点", 2,
                "2026-12-29T07:00:00", "2026-12-29T08:00:00", "CONFIRMED",
                "2026-12-19T10:00:00", null);
        insertBooking(room, "韩梅梅", "十一点开始", 2,
                "2026-12-29T11:00:00", "2026-12-29T12:00:00", "CONFIRMED",
                "2026-12-19T10:00:00", null);
        insertBooking(room, "韩梅梅", "已取消的会", 2,
                "2026-12-29T09:00:00", "2026-12-29T09:15:00", "CANCELLED",
                "2026-12-19T10:00:00", "2026-12-19T11:00:00");

        mockMvc.perform(get("/api/rooms/availability")
                        .param("start", "2026-12-29T09:00:00")
                        .param("end", "2026-12-29T11:00:00"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.rooms[0].available").value(false))
                .andExpect(jsonPath("$.rooms[0].conflicts", hasSize(3)))
                .andExpect(jsonPath("$.rooms[0].conflicts[0].startTime").value("2026-12-29T08:30:00"))
                .andExpect(jsonPath("$.rooms[0].conflicts[0].endTime").value("2026-12-29T09:30:00"))
                .andExpect(jsonPath("$.rooms[0].conflicts[0].bookingId").doesNotExist())
                .andExpect(jsonPath("$.rooms[0].conflicts[1].startTime").value("2026-12-29T09:30:00"))
                .andExpect(jsonPath("$.rooms[0].conflicts[2].startTime").value("2026-12-29T10:30:00"));
    }

    @Test
    void countsBookingCoveringWholeQueryAsConflictWithoutLeakingAcrossRoomsOrDates() throws Exception {
        long target = insertRoom("3F-301", 8, "3F 东侧", null, true);
        long covering = insertRoom("5F-501", 12, "5F 中庭", null, true);
        insertBooking(covering, "王芳", "全天研讨", 10,
                "2026-12-29T08:00:00", "2026-12-29T12:00:00", "CONFIRMED",
                "2026-12-19T10:00:00", null);
        insertBooking(target, "李雷", "次日的会", 2,
                "2026-12-30T09:00:00", "2026-12-30T10:00:00", "CONFIRMED",
                "2026-12-19T10:00:00", null);

        mockMvc.perform(get("/api/rooms/availability")
                        .param("start", "2026-12-29T09:00:00")
                        .param("end", "2026-12-29T10:00:00"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.rooms", hasSize(2)))
                .andExpect(jsonPath("$.rooms[0].room.id").value(target))
                .andExpect(jsonPath("$.rooms[0].available").value(true))
                .andExpect(jsonPath("$.rooms[0].conflicts", hasSize(0)))
                .andExpect(jsonPath("$.rooms[1].room.id").value(covering))
                .andExpect(jsonPath("$.rooms[1].available").value(false))
                .andExpect(jsonPath("$.rooms[1].conflicts", hasSize(1)))
                .andExpect(jsonPath("$.rooms[1].conflicts[0].startTime").value("2026-12-29T08:00:00"))
                .andExpect(jsonPath("$.rooms[1].conflicts[0].endTime").value("2026-12-29T12:00:00"));
    }

    @Test
    void rejectsEmptyOrReversedAvailabilityRange() throws Exception {
        mockMvc.perform(get("/api/rooms/availability")
                        .param("start", "2026-12-29T09:00:00")
                        .param("end", "2026-12-29T09:00:00"))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.code").value("INVALID_BOOKING_TIME"))
                .andExpect(jsonPath("$.detail").value("开始时间必须早于结束时间"))
                .andExpect(jsonPath("$.instance").value("/api/rooms/availability"));

        mockMvc.perform(get("/api/rooms/availability")
                        .param("start", "2026-12-29T10:00:00")
                        .param("end", "2026-12-29T09:00:00"))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.code").value("INVALID_BOOKING_TIME"))
                .andExpect(jsonPath("$.detail").value("开始时间必须早于结束时间"))
                .andExpect(jsonPath("$.instance").value("/api/rooms/availability"));
    }

    @Test
    void rejectsCrossDayAvailabilityRange() throws Exception {
        mockMvc.perform(get("/api/rooms/availability")
                        .param("start", "2026-12-29T23:00:00")
                        .param("end", "2026-12-30T01:00:00"))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.code").value("INVALID_BOOKING_TIME"))
                .andExpect(jsonPath("$.detail").value("开始与结束必须在同一自然日内"))
                .andExpect(jsonPath("$.instance").value("/api/rooms/availability"));

        mockMvc.perform(get("/api/rooms/availability")
                        .param("start", "2026-12-29T00:00:00")
                        .param("end", "2026-12-30T00:00:00"))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.code").value("INVALID_BOOKING_TIME"))
                .andExpect(jsonPath("$.detail").value("开始与结束必须在同一自然日内"));
    }

    @Test
    void rejectsMissingAvailabilityParams() throws Exception {
        mockMvc.perform(get("/api/rooms/availability").param("end", "2026-12-29T10:00:00"))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
                .andExpect(jsonPath("$.detail").value("缺少必填参数 start"))
                .andExpect(jsonPath("$.instance").value("/api/rooms/availability"));

        mockMvc.perform(get("/api/rooms/availability").param("start", "2026-12-29T09:00:00"))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
                .andExpect(jsonPath("$.detail").value("缺少必填参数 end"));
    }

    @Test
    void rejectsMalformedAvailabilityParams() throws Exception {
        mockMvc.perform(get("/api/rooms/availability")
                        .param("start", "2026-12-29 09:00")
                        .param("end", "2026-12-29T10:00:00"))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
                .andExpect(jsonPath("$.instance").value("/api/rooms/availability"));

        mockMvc.perform(get("/api/rooms/availability")
                        .param("start", "2026-12-29T09:00:00")
                        .param("end", "2026-12-29"))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
                .andExpect(jsonPath("$.instance").value("/api/rooms/availability"));
    }

    @Test
    void allowsSameDayAvailabilityQueryOutsideOpeningHours() throws Exception {
        long room = insertRoom("3F-301", 8, "3F 东侧", null, true);

        for (String[] range : new String[][] {
                {"2026-12-29T07:00:00", "2026-12-29T07:30:00"},
                {"2026-12-29T20:00:00", "2026-12-29T21:00:00"}}) {
            mockMvc.perform(get("/api/rooms/availability")
                            .param("start", range[0])
                            .param("end", range[1]))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.start").value(range[0]))
                    .andExpect(jsonPath("$.end").value(range[1]))
                    .andExpect(jsonPath("$.rooms", hasSize(1)))
                    .andExpect(jsonPath("$.rooms[0].room.id").value(room))
                    .andExpect(jsonPath("$.rooms[0].available").value(true));
        }
    }

    @Test
    void rejectsNonPositiveMinCapacity() throws Exception {
        for (String minCapacity : new String[] {"0", "-1"}) {
            mockMvc.perform(get("/api/rooms/availability")
                            .param("start", "2026-12-29T09:00:00")
                            .param("end", "2026-12-29T10:00:00")
                            .param("minCapacity", minCapacity))
                    .andExpect(status().isBadRequest())
                    .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                    .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
                    .andExpect(jsonPath("$.detail").value("最低参会人数必须为正整数"))
                    .andExpect(jsonPath("$.instance").value("/api/rooms/availability"));
        }
    }

    @Test
    void rejectsNonNumericMinCapacity() throws Exception {
        mockMvc.perform(get("/api/rooms/availability")
                        .param("start", "2026-12-29T09:00:00")
                        .param("end", "2026-12-29T10:00:00")
                        .param("minCapacity", "abc"))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
                .andExpect(jsonPath("$.instance").value("/api/rooms/availability"));
    }

    @Test
    void returnsEmptyRoomsWhenMinCapacityExceedsAllCapacities() throws Exception {
        insertRoom("3F-301", 8, "3F 东侧", null, true);

        mockMvc.perform(get("/api/rooms/availability")
                        .param("start", "2026-12-29T09:00:00")
                        .param("end", "2026-12-29T10:00:00")
                        .param("minCapacity", "9"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.rooms", hasSize(0)));
    }

    private long insertRoom(String name, int capacity, String location, String description, boolean active) {
        KeyHolder keyHolder = new GeneratedKeyHolder();
        jdbc.update(connection -> {
            PreparedStatement ps = connection.prepareStatement(
                    "INSERT INTO room (name, capacity, location, description, active) VALUES (?, ?, ?, ?, ?)",
                    Statement.RETURN_GENERATED_KEYS);
            ps.setString(1, name);
            ps.setInt(2, capacity);
            ps.setString(3, location);
            ps.setString(4, description);
            ps.setBoolean(5, active);
            return ps;
        }, keyHolder);
        return keyHolder.getKey().longValue();
    }

    private long insertBooking(
            long roomId,
            String booker,
            String purpose,
            int attendees,
            String startTime,
            String endTime,
            String status,
            String createdAt,
            String cancelledAt) {
        KeyHolder keyHolder = new GeneratedKeyHolder();
        jdbc.update(connection -> {
            PreparedStatement ps = connection.prepareStatement(
                    "INSERT INTO booking (room_id, booker, purpose, attendees, start_time, end_time, "
                            + "status, created_at, cancelled_at) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)",
                    Statement.RETURN_GENERATED_KEYS);
            ps.setLong(1, roomId);
            ps.setString(2, booker);
            ps.setString(3, purpose);
            ps.setInt(4, attendees);
            ps.setTimestamp(5, Timestamp.valueOf(LocalDateTime.parse(startTime)));
            ps.setTimestamp(6, Timestamp.valueOf(LocalDateTime.parse(endTime)));
            ps.setString(7, status);
            ps.setTimestamp(8, Timestamp.valueOf(LocalDateTime.parse(createdAt)));
            ps.setTimestamp(9, cancelledAt == null ? null : Timestamp.valueOf(LocalDateTime.parse(cancelledAt)));
            return ps;
        }, keyHolder);
        return keyHolder.getKey().longValue();
    }
}
