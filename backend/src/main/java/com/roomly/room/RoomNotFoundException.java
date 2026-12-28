package com.roomly.room;

import com.roomly.common.ApiException;
import org.springframework.http.HttpStatus;

public class RoomNotFoundException extends ApiException {

    public RoomNotFoundException() {
        super(HttpStatus.NOT_FOUND, "ROOM_NOT_FOUND", "会议室不存在");
    }
}
