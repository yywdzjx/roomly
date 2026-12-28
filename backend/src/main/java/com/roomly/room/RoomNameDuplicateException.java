package com.roomly.room;

import com.roomly.common.ApiException;
import org.springframework.http.HttpStatus;

public class RoomNameDuplicateException extends ApiException {

    public RoomNameDuplicateException() {
        super(HttpStatus.CONFLICT, "ROOM_NAME_DUPLICATE", "会议室名称已存在");
    }
}
