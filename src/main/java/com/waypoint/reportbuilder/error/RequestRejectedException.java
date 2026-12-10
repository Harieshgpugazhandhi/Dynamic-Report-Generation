package com.waypoint.reportbuilder.error;

import org.springframework.http.HttpStatus;

/** A request the caller can fix. The API returns its status and code instead of a generic 500. */
public class RequestRejectedException extends RuntimeException {
    private final HttpStatus status;
    private final String code;

    public RequestRejectedException(HttpStatus status, String code, String message) {
        super(message);
        this.status = status;
        this.code = code;
    }

    public HttpStatus getStatus() {
        return status;
    }

    public String getCode() {
        return code;
    }
}
