package com.roomly.room.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

public record RoomRequest(
        @NotBlank(message = "名称不能为空")
        @Size(max = 100, message = "名称不能超过 100 字")
        String name,
        @Positive(message = "容量必须为正整数")
        int capacity,
        @NotBlank(message = "位置不能为空")
        @Size(max = 200, message = "位置不能超过 200 字")
        String location,
        @Size(max = 500, message = "描述不能超过 500 字")
        String description) {
}
