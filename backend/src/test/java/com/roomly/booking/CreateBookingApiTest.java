package com.roomly.booking;

import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.nullValue;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.sql.PreparedStatement;
import java.sql.Statement;
import java.sql.Timestamp;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.LinkedHashMap;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.ResultActions;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(CreateBookingApiTest.FixedClockConfig.class)
class CreateBookingApiTest {

    private static final Instant NOW = Instant.parse("2026-12-28T02:00:00Z");

    @TestConfiguration
    static class FixedClockConfig {

        @Bean
        @Primary
        Clock fixedClock() {
            return Clock.fixed(NOW, ZoneId.of("Asia/Shanghai"));
        }
    }

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JdbcTemplate jdbc;

    @Autowired
    private ObjectMapper objectMapper;

    @BeforeEach
    void cleanDatabase() {
        jdbc.update("DELETE FROM booking");
        jdbc.update("DELETE FROM room");
    }

    @Test
    void createsConfirmedBookingAndMakesItVisibleInDayViewAndAvailability() throws Exception {
        long roomId = insertRoom("3F-301", 8, "3F 东侧", null, true);

        MvcResult result = postBooking(
                        validPayload(roomId, "2026-12-29T09:00:00", "2026-12-29T10:00:00"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.roomId").value(roomId))
                .andExpect(jsonPath("$.roomName").value("3F-301"))
                .andExpect(jsonPath("$.booker").value("王芳"))
                .andExpect(jsonPath("$.purpose").value("周会"))
                .andExpect(jsonPath("$.attendees").value(4))
                .andExpect(jsonPath("$.startTime").value("2026-12-29T09:00:00"))
                .andExpect(jsonPath("$.endTime").value("2026-12-29T10:00:00"))
                .andExpect(jsonPath("$.status").value("CONFIRMED"))
                .andExpect(jsonPath("$.createdAt").value("2026-12-28T10:00:00"))
                .andExpect(jsonPath("$.cancelledAt").value(nullValue()))
                .andReturn();
        long id = objectMapper.readTree(result.getResponse().getContentAsString()).get("id").asLong();
        assertEquals(1, countBookings());

        mockMvc.perform(get("/api/rooms/{id}/bookings", roomId).param("date", "2026-12-29"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].id").value(id))
                .andExpect(jsonPath("$[0].purpose").value("周会"));

        mockMvc.perform(get("/api/rooms/availability")
                        .param("start", "2026-12-29T09:00:00")
                        .param("end", "2026-12-29T10:00:00"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.rooms[0].room.id").value(roomId))
                .andExpect(jsonPath("$.rooms[0].available").value(false))
                .andExpect(jsonPath("$.rooms[0].conflicts", hasSize(1)))
                .andExpect(jsonPath("$.rooms[0].conflicts[0].startTime").value("2026-12-29T09:00:00"))
                .andExpect(jsonPath("$.rooms[0].conflicts[0].endTime").value("2026-12-29T10:00:00"));
    }

    @Test
    void acceptsMinimumAndMaximumDurationsOnFifteenMinuteGrid() throws Exception {
        long roomId = insertRoom("3F-301", 8, "3F 东侧", null, true);

        postBooking(validPayload(roomId, "2026-12-29T09:00:00", "2026-12-29T09:15:00"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.startTime").value("2026-12-29T09:00:00"))
                .andExpect(jsonPath("$.endTime").value("2026-12-29T09:15:00"));

        postBooking(validPayload(roomId, "2026-12-29T11:00:00", "2026-12-29T15:00:00"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.startTime").value("2026-12-29T11:00:00"))
                .andExpect(jsonPath("$.endTime").value("2026-12-29T15:00:00"));
    }

    @Test
    void rejectsDurationsOutsideFifteenMinutesToFourHours() throws Exception {
        long roomId = insertRoom("3F-301", 8, "3F 东侧", null, true);

        assertInvalidTime(
                validPayload(roomId, "2026-12-29T09:00:00", "2026-12-29T09:14:00"),
                "预约时长不能少于 15 分钟");
        assertInvalidTime(
                validPayload(roomId, "2026-12-29T09:00:00", "2026-12-29T13:15:00"),
                "预约时长不能超过 4 小时");
        assertEquals(0, countBookings());
    }

    @Test
    void rejectsTimesNotOnFifteenMinuteGrid() throws Exception {
        long roomId = insertRoom("3F-301", 8, "3F 东侧", null, true);

        assertInvalidTime(
                validPayload(roomId, "2026-12-29T09:05:00", "2026-12-29T10:00:00"),
                "开始时间必须落在 15 分钟格点上");
        assertInvalidTime(
                validPayload(roomId, "2026-12-29T09:00:00", "2026-12-29T10:05:00"),
                "结束时间必须落在 15 分钟格点上");
        assertInvalidTime(
                validPayload(roomId, "2026-12-29T09:00:01", "2026-12-29T10:00:00"),
                "开始时间必须落在 15 分钟格点上");
        assertEquals(0, countBookings());
    }

    @Test
    void rejectsStartNotBeforeEnd() throws Exception {
        long roomId = insertRoom("3F-301", 8, "3F 东侧", null, true);

        assertInvalidTime(
                validPayload(roomId, "2026-12-29T10:00:00", "2026-12-29T10:00:00"),
                "开始时间必须早于结束时间");
        assertInvalidTime(
                validPayload(roomId, "2026-12-29T10:00:00", "2026-12-29T09:00:00"),
                "开始时间必须早于结束时间");
        assertEquals(0, countBookings());
    }

    @Test
    void rejectsCrossDayBookingRange() throws Exception {
        long roomId = insertRoom("3F-301", 8, "3F 东侧", null, true);

        assertInvalidTime(
                validPayload(roomId, "2026-12-29T23:00:00", "2026-12-30T01:00:00"),
                "开始与结束必须在同一自然日内");
        assertEquals(0, countBookings());
    }

    @Test
    void enforcesOpeningHoursIncludingEndAtTwentyAndWeekends() throws Exception {
        long roomId = insertRoom("3F-301", 8, "3F 东侧", null, true);

        postBooking(validPayload(roomId, "2026-12-29T08:00:00", "2026-12-29T09:00:00"))
                .andExpect(status().isCreated());
        postBooking(validPayload(roomId, "2026-12-29T19:00:00", "2026-12-29T20:00:00"))
                .andExpect(status().isCreated());
        postBooking(validPayload(roomId, "2027-01-02T09:00:00", "2027-01-02T10:00:00"))
                .andExpect(status().isCreated());

        assertInvalidTime(
                validPayload(roomId, "2026-12-29T07:45:00", "2026-12-29T08:30:00"),
                "预约时间必须在营业时段 08:00–20:00 内");
        assertInvalidTime(
                validPayload(roomId, "2026-12-29T19:30:00", "2026-12-29T20:15:00"),
                "预约时间必须在营业时段 08:00–20:00 内");
        assertInvalidTime(
                validPayload(roomId, "2026-12-29T20:00:00", "2026-12-29T21:00:00"),
                "预约时间必须在营业时段 08:00–20:00 内");
        assertEquals(3, countBookings());
    }

    @Test
    void rejectsStartAtOrBeforeCurrentMomentFromInjectedClock() throws Exception {
        // Injected clock is fixed at 2026-12-28T10:00:00 Asia/Shanghai.
        long roomId = insertRoom("3F-301", 8, "3F 东侧", null, true);

        assertInvalidTime(
                validPayload(roomId, "2026-12-28T09:45:00", "2026-12-28T10:45:00"),
                "开始时间必须晚于当前时刻");
        assertInvalidTime(
                validPayload(roomId, "2026-12-28T10:00:00", "2026-12-28T11:00:00"),
                "开始时间必须晚于当前时刻");
        postBooking(validPayload(roomId, "2026-12-28T10:15:00", "2026-12-28T11:15:00"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.createdAt").value("2026-12-28T10:00:00"));
    }

    @Test
    void allowsBookingUpToThirtyDaysAheadAndRejectsTheNextDay() throws Exception {
        // Today from injected clock is 2026-12-28, so the last bookable day is 2027-01-27.
        long roomId = insertRoom("3F-301", 8, "3F 东侧", null, true);

        postBooking(validPayload(roomId, "2027-01-27T09:00:00", "2027-01-27T10:00:00"))
                .andExpect(status().isCreated());
        assertInvalidTime(
                validPayload(roomId, "2027-01-28T09:00:00", "2027-01-28T10:00:00"),
                "最多提前 30 天预约");
        assertEquals(1, countBookings());
    }

    private void assertInvalidTime(Map<String, Object> payload, String detail) throws Exception {
        postBooking(payload)
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.code").value("INVALID_BOOKING_TIME"))
                .andExpect(jsonPath("$.detail").value(detail))
                .andExpect(jsonPath("$.instance").value("/api/bookings"));
    }

    private Map<String, Object> validPayload(long roomId, String startTime, String endTime) {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("roomId", roomId);
        payload.put("booker", "王芳");
        payload.put("purpose", "周会");
        payload.put("attendees", 4);
        payload.put("startTime", startTime);
        payload.put("endTime", endTime);
        return payload;
    }

    private ResultActions postBooking(Map<String, Object> payload) throws Exception {
        return mockMvc.perform(post("/api/bookings")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(payload)));
    }

    private int countBookings() {
        return jdbc.queryForObject("SELECT COUNT(*) FROM booking", Integer.class);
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
