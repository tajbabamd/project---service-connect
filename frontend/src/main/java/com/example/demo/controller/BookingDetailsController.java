
package com.example.demo.controller;

import java.util.Map;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;

@Controller
public class BookingDetailsController {

    private static final ParameterizedTypeReference<
            Map<String, Object>> MAP_TYPE =
            new ParameterizedTypeReference<>() {};

    private final RestClient client;

    public BookingDetailsController(
            @Value("${serviceconnect.backend.base-url}")
            String backendUrl) {

        this.client = RestClient.builder()
                .baseUrl(backendUrl)
                .build();
    }

    @GetMapping("/customer/bookings/{bookingId}/details")
    public String customerBooking(
            @PathVariable Long bookingId,
            HttpServletRequest request,
            Model model) {

        return show(
                bookingId,
                request,
                model,
                "CUSTOMER",
                "/api/customers/bookings/{id}/details",
                "/customer/bookings");
    }

    @GetMapping("/worker/bookings/{bookingId}/details")
    public String workerBooking(
            @PathVariable Long bookingId,
            HttpServletRequest request,
            Model model) {

        return show(
                bookingId,
                request,
                model,
                "WORKER",
                "/api/workers/bookings/{id}/details",
                "/worker/bookings");
    }

    @GetMapping("/admin/bookings/{bookingId}/details")
    public String adminBooking(
            @PathVariable Long bookingId,
            HttpServletRequest request,
            Model model) {

        return show(
                bookingId,
                request,
                model,
                "ADMIN",
                "/api/admin/bookings/{id}/details",
                "/admin/bookings");
    }

    private String show(
            Long bookingId,
            HttpServletRequest request,
            Model model,
            String requiredRole,
            String apiPath,
            String returnPath) {

        HttpSession session =
                request.getSession(false);

        if (session == null ||
                !requiredRole.equals(
                        session.getAttribute("role")) ||
                !(session.getAttribute("jwtToken")
                        instanceof String token) ||
                token.isBlank()) {

            return "redirect:/login";
        }

        model.addAttribute("role", requiredRole);

        model.addAttribute("returnPath", returnPath);

        try {

            Map<String, Object> booking = client.get()
                    .uri(apiPath, bookingId)
                    .headers(headers ->
                            headers.setBearerAuth(token))
                    .retrieve()
                    .body(MAP_TYPE);

            if (booking == null) {

                model.addAttribute(
                        "error",
                        "No booking details received.");

            } else {

                model.addAttribute("booking", booking);
            }

        } catch (RestClientResponseException error) {

            int status =
                    error.getStatusCode().value();

            if (status == 401) {

                session.invalidate();

                return "redirect:/login?expired";
            }

            if (status == 403 || status == 404) {

                model.addAttribute(
                        "error",
                        "Booking not found or you cannot access it.");

            } else {

                model.addAttribute(
                        "error",
                        "Unable to load booking (HTTP "
                                + status + ").");
            }

        } catch (ResourceAccessException error) {

            model.addAttribute(
                    "error",
                    "Cannot connect to the backend on port 8090.");
        }

        return "booking_details";
    }
}
