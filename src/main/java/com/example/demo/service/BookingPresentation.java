package com.example.demo.service;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;

public final class BookingPresentation {

    private static final ZoneId SERVICE_ZONE =
            ZoneId.of("Asia/Kolkata");

    private BookingPresentation() {
    }

    public static boolean hasEnded(
            LocalDate date,
            LocalTime endTime) {

        LocalDateTime scheduledEnd =
                LocalDateTime.of(date, endTime);

        return !LocalDateTime.now(SERVICE_ZONE)
                .isBefore(scheduledEnd);
    }

    public static boolean isOverdue(
            String status,
            boolean appointmentEnded) {

        boolean unfinished =
                "ASSIGNED".equals(status)
                || "IN_PROGRESS".equals(status);

        return unfinished && appointmentEnded;
    }
}