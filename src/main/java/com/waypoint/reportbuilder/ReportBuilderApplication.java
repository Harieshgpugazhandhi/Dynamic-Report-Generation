package com.waypoint.reportbuilder;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
public class ReportBuilderApplication {
    public static void main(String[] args) {
        SpringApplication.run(ReportBuilderApplication.class, args);
    }
}
