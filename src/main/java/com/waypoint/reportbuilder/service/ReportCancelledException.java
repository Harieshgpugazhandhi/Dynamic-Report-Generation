package com.waypoint.reportbuilder.service;

public class ReportCancelledException extends RuntimeException {
    public ReportCancelledException() {
        super("Report generation was cancelled");
    }
}
