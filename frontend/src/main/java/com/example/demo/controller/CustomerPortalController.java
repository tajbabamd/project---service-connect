
package com.example.demo.controller;

import java.time.LocalDateTime;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.Map;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClientResponseException;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import com.example.demo.service.CustomerApiClient;

@Controller
@RequestMapping("/customer")
public class CustomerPortalController {

    private final CustomerApiClient api;

    public CustomerPortalController(CustomerApiClient api) {
        this.api = api;
    }

    // Get JWT from the logged-in customer's session.
    private String customerToken(HttpServletRequest request) {

        HttpSession session = request.getSession(false);

        if (session == null ||
                !"CUSTOMER".equals(session.getAttribute("role"))) {
            return null;
        }

        Object token = session.getAttribute("jwtToken");

        if (token instanceof String value && !value.isBlank()) {
            return value;
        }

        return null;
    }

    // Check whether the backend returned HTTP 401.
    private boolean isExpired(Exception error) {

        return error instanceof RestClientResponseException response
                && response.getStatusCode().value() == 401;
    }

    private void invalidateSession(HttpServletRequest request) {

        HttpSession session = request.getSession(false);

        if (session != null) {
            session.invalidate();
        }
    }

    // Convert technical HTTP errors into readable messages.
    private String errorMessage(Exception error) {

        if (error instanceof ResourceAccessException) {
            return "Cannot connect to backend. Check port 8090.";
        }

        if (error instanceof RestClientResponseException response) {

            String body = response.getResponseBodyAsString();

            if (body != null && !body.isBlank()
                    && !body.stripLeading().startsWith("{")
                    && !body.stripLeading().startsWith("<")) {

                if (body.length() > 300) {
                    return body.substring(0, 300);
                }

                return body;
            }

            return "Backend rejected the request (HTTP "
                    + response.getStatusCode().value() + ").";
        }

        return "Unexpected request error.";
    }

    // Handle errors while displaying a page.
    private String pageFailure(
            Exception error,
            HttpServletRequest request,
            Model model,
            String template) {

        if (isExpired(error)) {
            invalidateSession(request);
            return "redirect:/login?expired";
        }

        model.addAttribute("error", errorMessage(error));

        return template;
    }

    // Handle errors after submitting a form.
    private String actionFailure(
            Exception error,
            HttpServletRequest request,
            RedirectAttributes flash,
            String returnUrl) {

        if (isExpired(error)) {
            invalidateSession(request);
            return "redirect:/login?expired";
        }

        flash.addFlashAttribute(
                "error", errorMessage(error));

        return "redirect:" + returnUrl;
    }

    // Prepare address details for the backend.
    private Map<String, String> addressDetails(
            String addressLine,
            String area,
            String city,
            String state,
            String pincode) {

        return Map.of(
                "addressLine", addressLine,
                "area", area == null ? "" : area,
                "city", city,
                "state", state,
                "pincode", pincode);
    }

    // ===================================
    // STEP 7C - CUSTOMER ADDRESSES
    // ===================================

    @GetMapping("/addresses")
    public String addresses(
            HttpServletRequest request,
            Model model) {

        String token = customerToken(request);

        if (token == null) {
            return "redirect:/login";
        }

        model.addAttribute("addresses", List.of());

        try {

            model.addAttribute(
                    "addresses", api.getAddresses(token));

            return "customer_addresses";

        } catch (RestClientResponseException |
                 ResourceAccessException error) {

            return pageFailure(
                    error, request, model, "customer_addresses");
        }
    }

    @PostMapping("/addresses")
    public String addAddress(
            HttpServletRequest request,
            RedirectAttributes flash,
            @RequestParam String addressLine,
            @RequestParam(defaultValue = "") String area,
            @RequestParam String city,
            @RequestParam String state,
            @RequestParam String pincode) {

        String token = customerToken(request);

        if (token == null) {
            return "redirect:/login";
        }

        try {

            api.addAddress(
                    token,
                    addressDetails(
                            addressLine, area,
                            city, state, pincode));

            flash.addFlashAttribute(
                    "success", "Address added successfully.");

            return "redirect:/customer/addresses";

        } catch (RestClientResponseException |
                 ResourceAccessException error) {

            return actionFailure(
                    error, request, flash, "/customer/addresses");
        }
    }

    @PostMapping("/addresses/{addressId}/update")
    public String updateAddress(
            HttpServletRequest request,
            RedirectAttributes flash,
            @PathVariable Long addressId,
            @RequestParam String addressLine,
            @RequestParam(defaultValue = "") String area,
            @RequestParam String city,
            @RequestParam String state,
            @RequestParam String pincode) {

        String token = customerToken(request);

        if (token == null) {
            return "redirect:/login";
        }

        try {

            api.updateAddress(
                    token,
                    addressId,
                    addressDetails(
                            addressLine, area,
                            city, state, pincode));

            flash.addFlashAttribute(
                    "success", "Address updated successfully.");

            return "redirect:/customer/addresses";

        } catch (RestClientResponseException |
                 ResourceAccessException error) {

            return actionFailure(
                    error, request, flash, "/customer/addresses");
        }
    }

    @PostMapping("/addresses/{addressId}/default")
    public String makeDefault(
            HttpServletRequest request,
            RedirectAttributes flash,
            @PathVariable Long addressId) {

        String token = customerToken(request);

        if (token == null) {
            return "redirect:/login";
        }

        try {

            api.setDefaultAddress(token, addressId);

            flash.addFlashAttribute(
                    "success", "Default address changed.");

            return "redirect:/customer/addresses";

        } catch (RestClientResponseException |
                 ResourceAccessException error) {

            return actionFailure(
                    error, request, flash, "/customer/addresses");
        }
    }

    @PostMapping("/addresses/{addressId}/delete")
    public String deleteAddress(
            HttpServletRequest request,
            RedirectAttributes flash,
            @PathVariable Long addressId) {

        String token = customerToken(request);

        if (token == null) {
            return "redirect:/login";
        }

        try {

            api.deleteAddress(token, addressId);

            flash.addFlashAttribute(
                    "success", "Address deleted successfully.");

            return "redirect:/customer/addresses";

        } catch (RestClientResponseException |
                 ResourceAccessException error) {

            return actionFailure(
                    error, request, flash, "/customer/addresses");
        }
    }

    // ===================================
    // STEP 7D - SEARCH AVAILABLE WORKERS
    // ===================================

    @GetMapping("/workers/search")
    public String searchWorkers(
            HttpServletRequest request,
            Model model,
            @RequestParam(required = false) Long addressId,
            @RequestParam(required = false) Long categoryId,
            @RequestParam(required = false) String start,
            @RequestParam(required = false) String end) {

        String token = customerToken(request);

        if (token == null) {
            return "redirect:/login";
        }

        model.addAttribute("addresses", List.of());
        model.addAttribute("categories", List.of());
        model.addAttribute("workers", List.of());
        model.addAttribute("searched", false);
        model.addAttribute("selectedAddressId", addressId);
        model.addAttribute("selectedCategoryId", categoryId);
        model.addAttribute("start", start);
        model.addAttribute("end", end);

        try {

            model.addAttribute(
                    "addresses", api.getAddresses(token));

            model.addAttribute(
                    "categories", api.getCategories(token));

            boolean hasSearch =
                    addressId != null &&
                    categoryId != null &&
                    start != null &&
                    !start.isBlank() &&
                    end != null &&
                    !end.isBlank();

            if (hasSearch) {

                LocalDateTime startTime;
                LocalDateTime endTime;

                try {

                    startTime = LocalDateTime.parse(start);
                    endTime = LocalDateTime.parse(end);

                } catch (DateTimeParseException error) {

                    model.addAttribute(
                            "error",
                            "Please choose valid date and time values.");

                    return "customer_worker_search";
                }

                if (!startTime.toLocalDate()
                        .equals(endTime.toLocalDate())
                        || !startTime.isBefore(endTime)) {

                    model.addAttribute(
                            "error",
                            "Choose a start and later end on the same date.");

                    return "customer_worker_search";
                }

                model.addAttribute(
                        "workers",
                        api.searchWorkers(
                                token,
                                addressId,
                                categoryId,
                                start,
                                end));

                model.addAttribute("searched", true);

                model.addAttribute(
                        "bookingDate",
                        startTime.toLocalDate().toString());

                model.addAttribute(
                        "bookingStartTime",
                        startTime.toLocalTime().toString());

                model.addAttribute(
                        "bookingEndTime",
                        endTime.toLocalTime().toString());
            }

            return "customer_worker_search";

        } catch (RestClientResponseException |
                 ResourceAccessException error) {

            return pageFailure(
                    error, request, model, "customer_worker_search");
        }
    }

    // ===================================
    // STEP 7E - CUSTOMER BOOKINGS
    // ===================================

    @GetMapping("/bookings")
    public String bookings(
            HttpServletRequest request,
            Model model) {

        String token = customerToken(request);

        if (token == null) {
            return "redirect:/login";
        }

        model.addAttribute("bookings", List.of());

        try {

            model.addAttribute(
                    "bookings", api.getBookings(token));

            return "customer_bookings";

        } catch (RestClientResponseException |
                 ResourceAccessException error) {

            return pageFailure(
                    error, request, model, "customer_bookings");
        }
    }

    @PostMapping("/bookings")
    public String createBooking(
            HttpServletRequest request,
            RedirectAttributes flash,
            @RequestParam Long addressId,
            @RequestParam Long categoryId,
            @RequestParam String bookingDate,
            @RequestParam String startTime,
            @RequestParam String endTime,
            @RequestParam String serviceDescription) {

        String token = customerToken(request);

        if (token == null) {
            return "redirect:/login";
        }

        try {

            Map<String, Object> details = Map.of(
                    "addressId", addressId,
                    "categoryId", categoryId,
                    "bookingDate", bookingDate,
                    "startTime", startTime,
                    "endTime", endTime,
                    "serviceDescription", serviceDescription);

            Map<?, ?> created =
                    api.createBooking(token, details);

            String id = created == null
                    ? ""
                    : String.valueOf(created.get("bookingId"));

            String status = created == null
                    ? "UNKNOWN"
                    : String.valueOf(created.get("bookingStatus"));

            flash.addFlashAttribute(
                    "success",
                    "Booking #" + id + " created. Status: "
                    + status
                    + ("UNASSIGNED".equals(status)
                            ? " (no worker available yet)."
                            : "."));

            return "redirect:/customer/bookings";

        } catch (RestClientResponseException |
                 ResourceAccessException error) {

            return actionFailure(
                    error,
                    request,
                    flash,
                    "/customer/workers/search");
        }
    }

    @PostMapping("/bookings/{bookingId}/cancel")
    public String cancelBooking(
            HttpServletRequest request,
            RedirectAttributes flash,
            @PathVariable Long bookingId,
            @RequestParam(defaultValue = "") String reason) {

        String token = customerToken(request);

        if (token == null) {
            return "redirect:/login";
        }

        try {

            api.cancelBooking(token, bookingId, reason);

            flash.addFlashAttribute(
                    "success",
                    "Booking cancelled successfully.");

            return "redirect:/customer/bookings";

        } catch (RestClientResponseException |
                 ResourceAccessException error) {

            return actionFailure(
                    error,
                    request,
                    flash,
                    "/customer/bookings");
        }
    }
}
