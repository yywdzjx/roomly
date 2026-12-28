package com.roomly.booking;

import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.nullValue;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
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
import java.util.List;
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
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

    @Test
    void acceptsAttendeesWithinCapacity() throws Exception {
        long roomId = insertRoom("3F-301", 8, "3F 东侧", null, true);

        Map<String, Object> one = validPayload(roomId, "2026-12-29T09:00:00", "2026-12-29T10:00:00");
        one.put("attendees", 1);
        postBooking(one)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.attendees").value(1));

        Map<String, Object> full = validPayload(roomId, "2026-12-29T10:00:00", "2026-12-29T11:00:00");
        full.put("attendees", 8);
        postBooking(full)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.attendees").value(8));
    }

    @Test
    void rejectsAttendeesExceedingCapacity() throws Exception {
        long roomId = insertRoom("3F-302", 4, "3F 东侧", null, true);
        Map<String, Object> payload = validPayload(roomId, "2026-12-29T09:00:00", "2026-12-29T10:00:00");
        payload.put("attendees", 5);

        postBooking(payload)
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.code").value("ATTENDEES_EXCEED_CAPACITY"))
                .andExpect(jsonPath("$.detail").value("参会人数超过会议室容量"))
                .andExpect(jsonPath("$.instance").value("/api/bookings"));
        assertEquals(0, countBookings());
    }

    @Test
    void validatesRequiredFieldsAndLengths() throws Exception {
        long roomId = insertRoom("3F-301", 8, "3F 东侧", null, true);

        assertFieldError(payloadWithout(roomId, "booker"), "booker", "预约人不能为空");
        assertFieldError(payloadWith(roomId, "booker", "   "), "booker", "预约人不能为空");
        assertFieldError(payloadWith(roomId, "booker", "a".repeat(101)), "booker", "预约人不能超过 100 字");
        assertFieldError(payloadWithout(roomId, "purpose"), "purpose", "会议主题不能为空");
        assertFieldError(payloadWith(roomId, "purpose", "   "), "purpose", "会议主题不能为空");
        assertFieldError(payloadWith(roomId, "purpose", "a".repeat(101)), "purpose", "会议主题不能超过 100 字");
        assertFieldError(payloadWithout(roomId, "attendees"), "attendees", "参会人数不能为空");
        assertFieldError(payloadWith(roomId, "attendees", 0), "attendees", "参会人数至少为 1");
        assertFieldError(payloadWith(roomId, "attendees", -1), "attendees", "参会人数至少为 1");
        assertFieldError(payloadWithout(roomId, "roomId"), "roomId", "会议室不能为空");
        assertFieldError(payloadWithout(roomId, "startTime"), "startTime", "开始时间不能为空");
        assertFieldError(payloadWithout(roomId, "endTime"), "endTime", "结束时间不能为空");
        assertEquals(0, countBookings());

        Map<String, Object> atLimit = validPayload(roomId, "2026-12-29T09:00:00", "2026-12-29T10:00:00");
        atLimit.put("booker", "a".repeat(100));
        atLimit.put("purpose", "a".repeat(100));
        postBooking(atLimit)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.booker").value("a".repeat(100)))
                .andExpect(jsonPath("$.purpose").value("a".repeat(100)));
    }

    @Test
    void rejectsMalformedRequestBody() throws Exception {
        mockMvc.perform(post("/api/bookings")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"roomId\": 1,"))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
                .andExpect(jsonPath("$.detail").value("请求体格式不正确"))
                .andExpect(jsonPath("$.instance").value("/api/bookings"));

        long roomId = insertRoom("3F-301", 8, "3F 东侧", null, true);
        assertRejectedAsValidationFailed(validPayloadWithRaw(roomId, "attendees", "abc"));
        assertRejectedAsValidationFailed(
                validPayloadWithRaw(roomId, "startTime", "2026-12-29 09:00:00"));
        assertEquals(0, countBookings());
    }

    @Test
    void returnsNotFoundWhenRoomMissing() throws Exception {
        postBooking(validPayload(999999L, "2026-12-29T09:00:00", "2026-12-29T10:00:00"))
                .andExpect(status().isNotFound())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.code").value("ROOM_NOT_FOUND"))
                .andExpect(jsonPath("$.detail").value("会议室不存在"))
                .andExpect(jsonPath("$.instance").value("/api/bookings"));
        assertEquals(0, countBookings());
    }

    @Test
    void rejectsInactiveRoom() throws Exception {
        long roomId = insertRoom("5F-501", 12, "5F 中庭", null, false);

        postBooking(validPayload(roomId, "2026-12-29T09:00:00", "2026-12-29T10:00:00"))
                .andExpect(status().isConflict())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.code").value("ROOM_INACTIVE"))
                .andExpect(jsonPath("$.detail").value("会议室已停用，无法预约"))
                .andExpect(jsonPath("$.instance").value("/api/bookings"));
        assertEquals(0, countBookings());
    }

    @Test
    void rejectsPartiallyOverlappingConfirmedBookingWithConflictSlots() throws Exception {
        long roomId = insertRoom("3F-301", 8, "3F 东侧", null, true);
        insertBooking(roomId, "李雷", "早会", 4,
                "2026-12-29T09:00:00", "2026-12-29T10:00:00", "CONFIRMED",
                "2026-12-20T10:00:00", null);

        postBooking(validPayload(roomId, "2026-12-29T09:30:00", "2026-12-29T10:30:00"))
                .andExpect(status().isConflict())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.code").value("BOOKING_CONFLICT"))
                .andExpect(jsonPath("$.detail").value("所选时间段与已有预约冲突"))
                .andExpect(jsonPath("$.instance").value("/api/bookings"))
                .andExpect(jsonPath("$.conflicts", hasSize(1)))
                .andExpect(jsonPath("$.conflicts[0].startTime").value("2026-12-29T09:00:00"))
                .andExpect(jsonPath("$.conflicts[0].endTime").value("2026-12-29T10:00:00"))
                .andExpect(jsonPath("$.conflicts[0].bookingId").doesNotExist());
        assertEquals(1, countBookings());
    }

    @Test
    void rejectsBookingContainingOrContainedByConfirmedBooking() throws Exception {
        long container = insertRoom("3F-301", 8, "3F 东侧", null, true);
        long contained = insertRoom("5F-501", 12, "5F 中庭", null, true);
        insertBooking(container, "李雷", "十点的会", 4,
                "2026-12-29T10:00:00", "2026-12-29T11:00:00", "CONFIRMED",
                "2026-12-20T10:00:00", null);
        insertBooking(contained, "王芳", "长会", 6,
                "2026-12-29T09:00:00", "2026-12-29T12:00:00", "CONFIRMED",
                "2026-12-20T10:00:00", null);

        postBooking(validPayload(container, "2026-12-29T09:00:00", "2026-12-29T11:00:00"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("BOOKING_CONFLICT"))
                .andExpect(jsonPath("$.conflicts", hasSize(1)))
                .andExpect(jsonPath("$.conflicts[0].startTime").value("2026-12-29T10:00:00"))
                .andExpect(jsonPath("$.conflicts[0].endTime").value("2026-12-29T11:00:00"));

        postBooking(validPayload(contained, "2026-12-29T10:00:00", "2026-12-29T11:00:00"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("BOOKING_CONFLICT"))
                .andExpect(jsonPath("$.conflicts", hasSize(1)))
                .andExpect(jsonPath("$.conflicts[0].startTime").value("2026-12-29T09:00:00"))
                .andExpect(jsonPath("$.conflicts[0].endTime").value("2026-12-29T12:00:00"));

        assertEquals(2, countBookings());
    }

    @Test
    void listsAllConflictingSlotsInStartOrder() throws Exception {
        long roomId = insertRoom("3F-301", 8, "3F 东侧", null, true);
        insertBooking(roomId, "李雷", "十点半", 2,
                "2026-12-29T10:30:00", "2026-12-29T11:30:00", "CONFIRMED",
                "2026-12-20T10:00:00", null);
        insertBooking(roomId, "张伟", "八点半", 4,
                "2026-12-29T08:30:00", "2026-12-29T09:30:00", "CONFIRMED",
                "2026-12-20T10:00:00", null);
        insertBooking(roomId, "王芳", "九点半", 4,
                "2026-12-29T09:30:00", "2026-12-29T10:00:00", "CONFIRMED",
                "2026-12-20T10:00:00", null);
        insertBooking(roomId, "韩梅梅", "已取消", 2,
                "2026-12-29T09:00:00", "2026-12-29T09:15:00", "CANCELLED",
                "2026-12-20T10:00:00", "2026-12-20T11:00:00");

        postBooking(validPayload(roomId, "2026-12-29T09:00:00", "2026-12-29T11:00:00"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("BOOKING_CONFLICT"))
                .andExpect(jsonPath("$.conflicts", hasSize(3)))
                .andExpect(jsonPath("$.conflicts[0].startTime").value("2026-12-29T08:30:00"))
                .andExpect(jsonPath("$.conflicts[0].endTime").value("2026-12-29T09:30:00"))
                .andExpect(jsonPath("$.conflicts[1].startTime").value("2026-12-29T09:30:00"))
                .andExpect(jsonPath("$.conflicts[1].endTime").value("2026-12-29T10:00:00"))
                .andExpect(jsonPath("$.conflicts[2].startTime").value("2026-12-29T10:30:00"))
                .andExpect(jsonPath("$.conflicts[2].endTime").value("2026-12-29T11:30:00"));
        assertEquals(4, countBookings());
    }

    @Test
    void allowsBackToBackBookingsAgainstConfirmedBooking() throws Exception {
        long roomId = insertRoom("3F-301", 8, "3F 东侧", null, true);
        insertBooking(roomId, "李雷", "早会", 4,
                "2026-12-29T09:00:00", "2026-12-29T10:00:00", "CONFIRMED",
                "2026-12-20T10:00:00", null);

        postBooking(validPayload(roomId, "2026-12-29T10:00:00", "2026-12-29T11:00:00"))
                .andExpect(status().isCreated());
        postBooking(validPayload(roomId, "2026-12-29T08:00:00", "2026-12-29T09:00:00"))
                .andExpect(status().isCreated());
        assertEquals(3, countBookings());
    }

    @Test
    void ignoresCancelledBookingsWhenDetectingConflicts() throws Exception {
        long roomId = insertRoom("3F-301", 8, "3F 东侧", null, true);
        insertBooking(roomId, "李雷", "已取消的会", 4,
                "2026-12-29T09:00:00", "2026-12-29T10:00:00", "CANCELLED",
                "2026-12-20T10:00:00", "2026-12-20T11:00:00");

        postBooking(validPayload(roomId, "2026-12-29T09:00:00", "2026-12-29T10:00:00"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("CONFIRMED"));
        assertEquals(2, countBookings());
    }

    @Test
    void ignoresOtherRoomsWhenDetectingConflicts() throws Exception {
        long roomA = insertRoom("3F-301", 8, "3F 东侧", null, true);
        long roomB = insertRoom("3F-302", 4, "3F 东侧", null, true);
        insertBooking(roomA, "李雷", "隔壁的会", 4,
                "2026-12-29T09:00:00", "2026-12-29T10:00:00", "CONFIRMED",
                "2026-12-20T10:00:00", null);

        postBooking(validPayload(roomB, "2026-12-29T09:00:00", "2026-12-29T10:00:00"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.roomId").value(roomB));
        assertEquals(2, countBookings());
    }

    @Test
    void concurrentRequestsForSameRoomAndSlotYieldExactlyOneConfirmedBooking() throws Exception {
        long roomId = insertRoom("3F-301", 8, "3F 东侧", null, true);
        Map<String, Object> first = validPayload(roomId, "2026-12-29T09:00:00", "2026-12-29T10:00:00");
        Map<String, Object> second = validPayload(roomId, "2026-12-29T09:00:00", "2026-12-29T10:00:00");
        second.put("booker", "李雷");
        String firstJson = objectMapper.writeValueAsString(first);
        String secondJson = objectMapper.writeValueAsString(second);

        ExecutorService pool = Executors.newFixedThreadPool(2);
        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch go = new CountDownLatch(1);
        Callable<MvcResult> firstTask = () -> {
            ready.countDown();
            go.await();
            return mockMvc.perform(post("/api/bookings")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(firstJson))
                    .andReturn();
        };
        Callable<MvcResult> secondTask = () -> {
            ready.countDown();
            go.await();
            return mockMvc.perform(post("/api/bookings")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(secondJson))
                    .andReturn();
        };
        Future<MvcResult> firstFuture = pool.submit(firstTask);
        Future<MvcResult> secondFuture = pool.submit(secondTask);
        try {
            assertTrue(ready.await(5, TimeUnit.SECONDS));
            go.countDown();
            MvcResult firstResult = firstFuture.get(15, TimeUnit.SECONDS);
            MvcResult secondResult = secondFuture.get(15, TimeUnit.SECONDS);

            List<Integer> statuses = List.of(
                    firstResult.getResponse().getStatus(),
                    secondResult.getResponse().getStatus());
            assertTrue(statuses.containsAll(List.of(201, 409)), "statuses were " + statuses);
            MvcResult conflictResult = firstResult.getResponse().getStatus() == 409
                    ? firstResult
                    : secondResult;
            assertEquals(
                    "BOOKING_CONFLICT",
                    objectMapper.readTree(conflictResult.getResponse().getContentAsString())
                            .get("code")
                            .asText());
            assertEquals(1, countBookings());
            assertEquals(1, jdbc.queryForObject(
                    "SELECT COUNT(*) FROM booking WHERE status = 'CONFIRMED'", Integer.class));
        } finally {
            pool.shutdownNow();
        }
    }

    private void assertFieldError(Map<String, Object> payload, String field, String message) throws Exception {
        postBooking(payload)
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
                .andExpect(jsonPath("$.instance").value("/api/bookings"))
                .andExpect(jsonPath("$.fields." + field).value(message));
    }

    private void assertRejectedAsValidationFailed(String rawJson) throws Exception {
        mockMvc.perform(post("/api/bookings")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(rawJson))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
                .andExpect(jsonPath("$.instance").value("/api/bookings"));
    }

    private Map<String, Object> payloadWithout(long roomId, String field) {
        Map<String, Object> payload = validPayload(roomId, "2026-12-29T09:00:00", "2026-12-29T10:00:00");
        payload.remove(field);
        return payload;
    }

    private Map<String, Object> payloadWith(long roomId, String field, Object value) {
        Map<String, Object> payload = validPayload(roomId, "2026-12-29T09:00:00", "2026-12-29T10:00:00");
        payload.put(field, value);
        return payload;
    }

    private String validPayloadWithRaw(long roomId, String field, String rawValue) throws Exception {
        Map<String, Object> payload = validPayload(roomId, "2026-12-29T09:00:00", "2026-12-29T10:00:00");
        payload.put(field, rawValue);
        return objectMapper.writeValueAsString(payload);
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
