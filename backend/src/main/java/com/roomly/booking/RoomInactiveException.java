package com.roomly.booking;

import com.roomly.common.ApiException;
import org.springframework.http.HttpStatus;

public class RoomInactiveException extends ApiException {

    public RoomInactiveException() {
        super(HttpStatus.CONFLICT, "ROOM_INACTIVE", "会议室已停用，无法预约");
    }
}
