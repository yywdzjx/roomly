package com.roomly.booking;

import com.roomly.common.ApiException;
import org.springframework.http.HttpStatus;

public class InvalidBookingTimeException extends ApiException {

    public InvalidBookingTimeException(String detail) {
        super(HttpStatus.BAD_REQUEST, "INVALID_BOOKING_TIME", detail);
    }
}
