package com.waypoint.reportbuilder.export;

/** Lets a writer surface a checked IO failure through the row consumer. */
public class ExportWriteException extends RuntimeException {
    public ExportWriteException(Throwable cause) {
        super(cause);
    }
}
