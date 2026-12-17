package com.example.demo.service;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mail.MailException;
import org.springframework.mail.MailSender;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

@Service
@ConditionalOnProperty(
        name = "serviceconnect.reminders.enabled",
        havingValue = "true")
public class AppointmentReminderService {

    private static final Logger log =
            LoggerFactory.getLogger(
                    AppointmentReminderService.class);

    private static final ZoneId SERVICE_ZONE =
            ZoneId.of("Asia/Kolkata");

    private static final DateTimeFormatter DISPLAY =
            DateTimeFormatter.ofPattern(
                    "dd MMM uuuu, HH:mm");

    private final JdbcTemplate jdbc;
    private final TransactionTemplate transactions;
    private final MailSender mailSender;
    private final String from;
    private final Set<String> allowedRecipients;

    public AppointmentReminderService(
            JdbcTemplate jdbc,
            TransactionTemplate transactions,
            MailSender mailSender,
            @Value("${serviceconnect.reminders.from}")
                    String from,
            @Value("${serviceconnect.reminders.allowed-recipients:}")
                    String allowedRecipients) {

        this.jdbc = jdbc;
        this.transactions = transactions;
        this.mailSender = mailSender;
        this.from = from;

        this.allowedRecipients =
                Arrays.stream(allowedRecipients.split(","))
                        .map(String::trim)
                        .filter(email -> !email.isEmpty())
                        .map(email ->
                                email.toLowerCase(Locale.ROOT))
                        .collect(Collectors.toSet());

        if (from.isBlank()
                || this.allowedRecipients.isEmpty()) {

            throw new IllegalArgumentException(
                    "Set reminder sender and allowed recipient inboxes");
        }
    }

    @Scheduled(
            fixedDelayString =
                    "${serviceconnect.reminders.poll-ms:60000}",
            initialDelayString =
                    "${serviceconnect.reminders.poll-ms:60000}")
    public void sendDueReminders() {

        LocalDateTime now =
                LocalDateTime.now(SERVICE_ZONE);

        // Find upcoming assignments inside the reminder window.
        List<Long> bookingIds = jdbc.queryForList("""
                SELECT b.booking_id
                FROM bookings b
                JOIN workers w
                    ON w.worker_id = b.worker_id
                JOIN users u
                    ON u.user_id = w.user_id
                LEFT JOIN booking_reminders r
                    ON r.booking_id = b.booking_id
                WHERE b.booking_status = 'ASSIGNED'
                  AND u.account_status = 'ACTIVE'
                  AND TIMESTAMP(
                        b.booking_date, b.start_time) > ?
                  AND TIMESTAMP(
                        b.booking_date, b.start_time) <= ?
                  AND (
                      r.booking_id IS NULL
                      OR r.worker_id <> b.worker_id
                      OR NOT (
                          r.assignment_time <=> b.assigned_at)
                      OR (
                          r.sent_at IS NULL
                          AND r.attempts < 5
                          AND (
                              r.next_attempt_at IS NULL
                              OR r.next_attempt_at <= ?
                          )
                      )
                  )
                ORDER BY
                    b.booking_date,
                    b.start_time,
                    b.booking_id
                """,
                Long.class,
                now,
                now.plusHours(1),
                now);

        for (Long bookingId : bookingIds) {

            try {
                transactions.executeWithoutResult(
                        transaction -> sendOne(bookingId));

            } catch (RuntimeException exception) {

                log.error(
                        "Reminder transaction failed for booking {} ({})",
                        bookingId,
                        exception.getClass().getSimpleName());
            }
        }
    }

    private void sendOne(Long bookingId) {

        // Reload and lock the booking before sending.
        List<ReminderBooking> bookings = jdbc.query("""
                SELECT
                    b.booking_id,
                    b.worker_id,
                    b.assigned_at,
                    b.booking_status,
                    TIMESTAMP(
                        b.booking_date, b.start_time) AS slot_start,
                    TIMESTAMP(
                        b.booking_date, b.end_time) AS slot_end,
                    u.email,
                    u.full_name,
                    u.account_status
                FROM bookings b
                JOIN workers w
                    ON w.worker_id = b.worker_id
                JOIN users u
                    ON u.user_id = w.user_id
                WHERE b.booking_id = ?
                FOR UPDATE
                """,
                (row, index) -> new ReminderBooking(
                        row.getLong("booking_id"),
                        row.getLong("worker_id"),
                        row.getObject(
                                "assigned_at",
                                LocalDateTime.class),
                        row.getString("booking_status"),
                        row.getObject(
                                "slot_start",
                                LocalDateTime.class),
                        row.getObject(
                                "slot_end",
                                LocalDateTime.class),
                        row.getString("email"),
                        row.getString("full_name"),
                        row.getString("account_status")),
                bookingId);

        if (bookings.isEmpty()) {
            return;
        }

        ReminderBooking booking =
                bookings.getFirst();

        LocalDateTime now =
                LocalDateTime.now(SERVICE_ZONE);

        // Recheck current eligibility after acquiring the lock.
        if (!"ASSIGNED".equals(booking.status())
                || !"ACTIVE".equals(booking.accountStatus())
                || !booking.start().isAfter(now)
                || booking.start().isAfter(now.plusHours(1))
                || !allowedRecipients.contains(
                        booking.email()
                                .toLowerCase(Locale.ROOT))) {

            return;
        }

        // Create the record if this booking has no reminder row.
        jdbc.update("""
                INSERT INTO booking_reminders
                    (
                        booking_id,
                        worker_id,
                        assignment_time
                    )
                VALUES (?, ?, ?)
                ON DUPLICATE KEY UPDATE
                    booking_id = booking_id
                """,
                booking.id(),
                booking.workerId(),
                booking.assignmentTime());

        // Reset reminder state if the booking has a new assignment.
        jdbc.update("""
                UPDATE booking_reminders
                SET worker_id = ?,
                    assignment_time = ?,
                    sent_at = NULL,
                    attempts = 0,
                    next_attempt_at = NULL
                WHERE booking_id = ?
                  AND (
                      worker_id <> ?
                      OR NOT (assignment_time <=> ?)
                  )
                """,
                booking.workerId(),
                booking.assignmentTime(),
                booking.id(),
                booking.workerId(),
                booking.assignmentTime());

        // Check whether this assignment is ready for an attempt.
        List<Long> ready = jdbc.queryForList("""
                SELECT booking_id
                FROM booking_reminders
                WHERE booking_id = ?
                  AND sent_at IS NULL
                  AND attempts < 5
                  AND (
                      next_attempt_at IS NULL
                      OR next_attempt_at <= ?
                  )
                FOR UPDATE
                """,
                Long.class,
                booking.id(),
                now);

        if (ready.isEmpty()) {
            return;
        }

        SimpleMailMessage message =
                new SimpleMailMessage();

        message.setFrom(from);

        message.setTo(booking.email());

        message.setSubject(
                "ServiceConnect appointment reminder - Booking #"
                        + booking.id());

        message.setText("""
                Hello %s,

                You have an assigned ServiceConnect appointment coming up.

                Booking number: %d
                Start: %s
                End: %s
                Time zone: Asia/Kolkata (India local time)

                Please log in to your worker portal to review the service
                address and appointment details and prepare for the visit.

                ServiceConnect
                """.formatted(
                        booking.name(),
                        booking.id(),
                        booking.start().format(DISPLAY),
                        booking.end().format(DISPLAY)));

        try {
            mailSender.send(message);

        } catch (MailException exception) {

            jdbc.update("""
                    UPDATE booking_reminders
                    SET attempts = attempts + 1,
                        next_attempt_at = ?
                    WHERE booking_id = ?
                    """,
                    now.plusMinutes(5),
                    booking.id());

            log.warn(
                    "Email reminder failed for booking {} ({})",
                    booking.id(),
                    exception.getClass().getSimpleName());

            return;
        }

        // Record successful SMTP submission.
        jdbc.update("""
                UPDATE booking_reminders
                SET sent_at = ?,
                    attempts = attempts + 1,
                    next_attempt_at = NULL
                WHERE booking_id = ?
                """,
                LocalDateTime.now(SERVICE_ZONE),
                booking.id());

        log.info(
                "Email reminder accepted by SMTP for booking {}",
                booking.id());
    }

    private record ReminderBooking(
            Long id,
            Long workerId,
            LocalDateTime assignmentTime,
            String status,
            LocalDateTime start,
            LocalDateTime end,
            String email,
            String name,
            String accountStatus) {
    }
}