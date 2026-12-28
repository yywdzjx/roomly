package com.roomly.booking;

import com.roomly.common.ApiException;
import org.springframework.http.HttpStatus;

public class AttendeesExceedCapacityException extends ApiException {

    public AttendeesExceedCapacityException() {
        super(HttpStatus.BAD_REQUEST, "ATTENDEES_EXCEED_CAPACITY", "参会人数超过会议室容量");
    }
}
