package com.raceengineer.exception;

public class InvalidTelemetryPacketException extends RuntimeException {

    public InvalidTelemetryPacketException(String message) {
        super(message);
    }

    public InvalidTelemetryPacketException(String message, Throwable cause) {
        super(message, cause);
    }
}
