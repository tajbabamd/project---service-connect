package com.example.demo.controller;

import java.util.LinkedHashMap;
import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import com.example.demo.entity.Booking;
import com.example.demo.entity.BookingStatus;
import com.example.demo.entity.Customer;
import com.example.demo.entity.User;
import com.example.demo.entity.Worker;
import com.example.demo.repository.BookingRepository;
import com.example.demo.repository.CustomerRepository;
import com.example.demo.repository.WorkerRepository;
import com.example.demo.service.BookingPresentation;

@RestController
@RequestMapping("/api")
@Transactional(readOnly = true)
public class BookingDetailsController {

    private final BookingRepository bookingRepository;
    private final CustomerRepository customerRepository;
    private final WorkerRepository workerRepository;

    public BookingDetailsController(
            BookingRepository bookingRepository,
            CustomerRepository customerRepository,
            WorkerRepository workerRepository) {

        this.bookingRepository = bookingRepository;
        this.customerRepository = customerRepository;
        this.workerRepository = workerRepository;
    }

    @GetMapping("/customers/bookings/{bookingId}/details")
    public Map<String, Object> customerDetails(
            @AuthenticationPrincipal User user,
            @PathVariable Long bookingId) {

        Customer customer = customerRepository
                .findByUser_UserId(user.getUserId())
                .orElseThrow(() -> notFound());

        Booking booking = bookingRepository
                .findByBookingIdAndCustomer_CustomerId(
                        bookingId,
                        customer.getCustomerId())
                .orElseThrow(() -> notFound());

        return details(booking, true);
    }

    @GetMapping("/workers/bookings/{bookingId}/details")
    public Map<String, Object> workerDetails(
            @AuthenticationPrincipal User user,
            @PathVariable Long bookingId) {

        Worker worker = workerRepository
                .findByUser_UserId(user.getUserId())
                .orElseThrow(() -> notFound());

        Booking booking = bookingRepository
                .findByBookingIdAndWorker_WorkerId(
                        bookingId,
                        worker.getWorkerId())
                .orElseThrow(() -> notFound());

        return details(booking, false);
    }

    @GetMapping("/admin/bookings/{bookingId}/details")
    public Map<String, Object> adminDetails(
            @PathVariable Long bookingId) {

        Booking booking = bookingRepository
                .findById(bookingId)
                .orElseThrow(() -> notFound());

        return details(booking, false);
    }

    private ResponseStatusException notFound() {

        return new ResponseStatusException(
                HttpStatus.NOT_FOUND,
                "Booking not found");
    }

    private Map<String, Object> details(
            Booking booking,
            boolean customerView) {

        Map<String, Object> result =
                new LinkedHashMap<>();

        result.put("bookingId",
                booking.getBookingId());

        result.put("bookingStatus",
                booking.getBookingStatus().name());

        result.put("bookingDate",
                booking.getBookingDate());

        result.put("startTime",
                booking.getStartTime());

        result.put("endTime",
                booking.getEndTime());

        result.put("serviceDescription",
                booking.getServiceDescription());

        result.put("categoryName",
                booking.getCategory().getCategoryName());

        result.put("customerName",
                booking.getCustomer()
                        .getUser().getFullName());

        Worker worker = booking.getWorker();

        result.put("workerName",
                worker == null
                        ? null
                        : worker.getUser().getFullName());

        boolean appointmentEnded =
                BookingPresentation.hasEnded(
                        booking.getBookingDate(),
                        booking.getEndTime());

        boolean overdue =
                BookingPresentation.isOverdue(
                        booking.getBookingStatus().name(),
                        appointmentEnded);

        result.put("appointmentEnded",
                appointmentEnded);

        result.put("overdue",
                overdue);

        boolean activeAssignment =
                booking.getBookingStatus()
                        == BookingStatus.ASSIGNED
                || booking.getBookingStatus()
                        == BookingStatus.IN_PROGRESS;

        boolean canShowWorkerMobile =
                customerView
                && worker != null
                && activeAssignment
                && !appointmentEnded;

        result.put("workerMobile",
                canShowWorkerMobile
                        ? worker.getUser().getMobile()
                        : null);

        result.put("addressLine",
                booking.getAddress().getAddressLine());

        result.put("area",
                booking.getAddress().getArea());

        result.put("city",
                booking.getAddress().getCity());

        result.put("state",
                booking.getAddress().getState());

        result.put("pincode",
                booking.getAddress().getPincode());

        result.put("assignedAt",
                booking.getAssignedAt());

        result.put("completedAt",
                booking.getCompletedAt());

        result.put("cancellationReason",
                booking.getCancellationReason());

        return result;
    }

    @ExceptionHandler(ResponseStatusException.class)
    public ResponseEntity<String> handleBookingNotFound(
            ResponseStatusException exception) {

        return ResponseEntity
                .status(exception.getStatusCode())
                .body("Booking not found");
    }
}