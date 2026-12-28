package com.roomly.booking.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.LocalDateTime;

public record CreateBookingRequest(
        @NotNull(message = "会议室不能为空")
        Long roomId,
        @NotBlank(message = "预约人不能为空")
        @Size(max = 100, message = "预约人不能超过 100 字")
        String booker,
        @NotBlank(message = "会议主题不能为空")
        @Size(max = 100, message = "会议主题不能超过 100 字")
        String purpose,
        @NotNull(message = "参会人数不能为空")
        @Min(value = 1, message = "参会人数至少为 1")
        Integer attendees,
        @NotNull(message = "开始时间不能为空")
        LocalDateTime startTime,
        @NotNull(message = "结束时间不能为空")
        LocalDateTime endTime) {
}
