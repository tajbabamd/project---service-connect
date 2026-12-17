
package com.example.demo.controller;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Consumer;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;

import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClientResponseException;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import com.example.demo.service.AdminApiClient;

@Controller
@RequestMapping("/admin")
public class AdminPortalController {

    private final AdminApiClient api;

    public AdminPortalController(AdminApiClient api) {
        this.api = api;
    }

    // -----------------------------
    // SESSION HELPERS
    // -----------------------------

    private String adminToken(HttpServletRequest request) {

        HttpSession session = request.getSession(false);

        if (session == null ||
                !"ADMIN".equals(session.getAttribute("role"))) {
            return null;
        }

        Object token = session.getAttribute("jwtToken");

        if (token instanceof String jwt && !jwt.isBlank()) {
            return jwt;
        }

        return null;
    }

    private void preparePage(
            HttpServletRequest request,
            Model model) {

        HttpSession session = request.getSession(false);

        model.addAttribute("adminName",
                session.getAttribute("fullName"));

        model.addAttribute("formToken",
                session.getAttribute("adminFormToken"));
    }

    private void clearSession(HttpServletRequest request) {

        HttpSession session = request.getSession(false);

        if (session != null) {
            session.invalidate();
        }
    }

    private boolean expired(RestClientResponseException e) {
        return e.getStatusCode().value() == 401;
    }

    private String errorMessage(Exception e) {

        if (e instanceof ResourceAccessException) {
            return "Cannot connect to backend on port 8090.";
        }

        if (e instanceof RestClientResponseException response) {

            String body = response.getResponseBodyAsString();

            if (body != null && !body.isBlank()
                    && !body.stripLeading().startsWith("{")
                    && !body.stripLeading().startsWith("<")) {

                return body.length() > 300
                        ? body.substring(0, 300)
                        : body;
            }

            return "Backend rejected request (HTTP "
                    + response.getStatusCode().value() + ").";
        }

        return "An unexpected error occurred.";
    }

    private String pageError(
            Exception e,
            HttpServletRequest request,
            Model model,
            String template) {

        if (e instanceof RestClientResponseException response
                && expired(response)) {

            clearSession(request);
            return "redirect:/login?expired";
        }

        model.addAttribute("error", errorMessage(e));
        return template;
    }

    private boolean validFormToken(
            HttpServletRequest request,
            String submittedToken) {

        HttpSession session = request.getSession(false);

        if (session == null || submittedToken == null) {
            return false;
        }

        Object expected =
                session.getAttribute("adminFormToken");

        return expected instanceof String value
                && Objects.equals(value, submittedToken);
    }

    private String perform(
            HttpServletRequest request,
            RedirectAttributes flash,
            String formToken,
            String returnUrl,
            String successMessage,
            Consumer<String> operation) {

        String jwt = adminToken(request);

        if (jwt == null) {
            return "redirect:/login";
        }

        if (!validFormToken(request, formToken)) {

            flash.addFlashAttribute(
                    "error", "Invalid form token. Reload the page.");

            return "redirect:" + returnUrl;
        }

        try {

            operation.accept(jwt);

            flash.addFlashAttribute(
                    "success", successMessage);

        } catch (RestClientResponseException e) {

            if (expired(e)) {
                clearSession(request);
                return "redirect:/login?expired";
            }

            flash.addFlashAttribute("error", errorMessage(e));

        } catch (ResourceAccessException e) {

            flash.addFlashAttribute("error", errorMessage(e));
        }

        return "redirect:" + returnUrl;
    }

    // -----------------------------
    // DASHBOARD
    // -----------------------------

    @GetMapping("/dashboard")
    public String dashboard(
            HttpServletRequest request,
            Model model) {

        String jwt = adminToken(request);

        if (jwt == null) {
            return "redirect:/login";
        }

        preparePage(request, model);

        model.addAttribute("pendingWorkersCount", 0);
        model.addAttribute("pendingDocumentsCount", 0);
        model.addAttribute("customerCount", 0);
        model.addAttribute("workerCount", 0);
        model.addAttribute("bookingCount", 0);

        try {

            model.addAttribute(
                    "pendingWorkersCount",
                    api.getList(jwt,
                            "/api/admin/workers/pending").size());

            model.addAttribute(
                    "pendingDocumentsCount",
                    api.getList(jwt,
                            "/api/admin/documents/pending").size());

            model.addAttribute(
                    "customerCount",
                    api.getList(jwt,
                            "/api/admin/directory/customers").size());

            model.addAttribute(
                    "workerCount",
                    api.getList(jwt,
                            "/api/admin/directory/workers").size());

            model.addAttribute(
                    "bookingCount",
                    api.getList(jwt,
                            "/api/admin/bookings").size());

        } catch (RestClientResponseException |
                 ResourceAccessException e) {

            return pageError(
                    e, request, model, "admin_dashboard");
        }

        return "admin_dashboard";
    }

    // -----------------------------
    // WORKER + DOCUMENT REVIEWS
    // -----------------------------

    @GetMapping("/reviews")
    public String reviews(
            HttpServletRequest request,
            Model model) {

        String jwt = adminToken(request);

        if (jwt == null) {
            return "redirect:/login";
        }

        preparePage(request, model);

        model.addAttribute("workers", List.of());
        model.addAttribute("documents", List.of());

        try {

            model.addAttribute(
                    "workers",
                    api.getList(jwt,
                            "/api/admin/workers/pending"));

            model.addAttribute(
                    "documents",
                    api.getList(jwt,
                            "/api/admin/documents/pending"));

        } catch (RestClientResponseException |
                 ResourceAccessException e) {

            return pageError(
                    e, request, model, "admin_reviews");
        }

        return "admin_reviews";
    }

    @PostMapping("/documents/{id}/verify")
    public String verifyDocument(
            HttpServletRequest request,
            RedirectAttributes flash,
            @PathVariable Long id,
            @RequestParam String formToken) {

        return perform(
                request, flash, formToken,
                "/admin/reviews",
                "Document verified successfully.",
                jwt -> api.put(jwt,
                        "/api/admin/documents/" + id + "/verify"));
    }

    @PostMapping("/documents/{id}/reject")
    public String rejectDocument(
            HttpServletRequest request,
            RedirectAttributes flash,
            @PathVariable Long id,
            @RequestParam String formToken) {

        return perform(
                request, flash, formToken,
                "/admin/reviews",
                "Document rejected.",
                jwt -> api.put(jwt,
                        "/api/admin/documents/" + id + "/reject"));
    }

    @GetMapping("/documents/{id}/download")
    public ResponseEntity<?> downloadDocument(
            HttpServletRequest request,
            @PathVariable Long id) {

        String jwt = adminToken(request);

        if (jwt == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body("Administrator login required.");
        }

        try {

            ResponseEntity<byte[]> document =
                    api.downloadDocument(jwt, id);

            HttpHeaders headers = new HttpHeaders();

            headers.setContentType(
                    MediaType.APPLICATION_OCTET_STREAM);

            headers.setCacheControl("no-store");

            headers.set("X-Content-Type-Options", "nosniff");

            String disposition = document.getHeaders()
                    .getFirst(HttpHeaders.CONTENT_DISPOSITION);

            if (disposition != null) {
                headers.set(
                        HttpHeaders.CONTENT_DISPOSITION,
                        disposition);
            }

            return new ResponseEntity<>(
                    document.getBody(),
                    headers,
                    HttpStatus.OK);

        } catch (RestClientResponseException e) {

            if (expired(e)) {
                clearSession(request);
            }

            return ResponseEntity
                    .status(e.getStatusCode())
                    .body("Document could not be downloaded.");

        } catch (ResourceAccessException e) {

            return ResponseEntity
                    .status(HttpStatus.BAD_GATEWAY)
                    .body("Backend unavailable.");
        }
    }

    @PostMapping("/workers/{id}/approve")
    public String approveWorker(
            HttpServletRequest request,
            RedirectAttributes flash,
            @PathVariable Long id,
            @RequestParam String formToken) {

        return perform(
                request, flash, formToken,
                "/admin/reviews",
                "Worker approved successfully.",
                jwt -> api.put(jwt,
                        "/api/admin/workers/" + id + "/approve"));
    }

    @PostMapping("/workers/{id}/reject")
    public String rejectWorker(
            HttpServletRequest request,
            RedirectAttributes flash,
            @PathVariable Long id,
            @RequestParam String formToken,
            @RequestParam String reason) {

        return perform(
                request, flash, formToken,
                "/admin/reviews",
                "Worker registration rejected.",
                jwt -> api.put(
                        jwt,
                        "/api/admin/workers/" + id + "/reject",
                        Map.of("reason", reason)));
    }

    // -----------------------------
    // SERVICE CATEGORIES
    // -----------------------------

    @GetMapping("/categories")
    public String categories(
            HttpServletRequest request,
            Model model) {

        String jwt = adminToken(request);

        if (jwt == null) {
            return "redirect:/login";
        }

        preparePage(request, model);
        model.addAttribute("categories", List.of());

        try {

            model.addAttribute(
                    "categories",
                    api.getList(jwt,
                            "/api/admin/categories"));

        } catch (RestClientResponseException |
                 ResourceAccessException e) {

            return pageError(
                    e, request, model, "admin_categories");
        }

        return "admin_categories";
    }

    @PostMapping("/categories")
    public String addCategory(
            HttpServletRequest request,
            RedirectAttributes flash,
            @RequestParam String formToken,
            @RequestParam String categoryName,
            @RequestParam(defaultValue = "") String description) {

        return perform(
                request, flash, formToken,
                "/admin/categories",
                "Category created successfully.",
                jwt -> api.post(
                        jwt,
                        "/api/admin/categories",
                        Map.of(
                                "categoryName", categoryName,
                                "description", description)));
    }

    @PostMapping("/categories/{id}/update")
    public String updateCategory(
            HttpServletRequest request,
            RedirectAttributes flash,
            @PathVariable Long id,
            @RequestParam String formToken,
            @RequestParam String categoryName,
            @RequestParam(defaultValue = "") String description) {

        return perform(
                request, flash, formToken,
                "/admin/categories",
                "Category updated.",
                jwt -> api.put(
                        jwt,
                        "/api/admin/categories/" + id,
                        Map.of(
                                "categoryName", categoryName,
                                "description", description)));
    }

    @PostMapping("/categories/{id}/status")
    public String changeCategoryStatus(
            HttpServletRequest request,
            RedirectAttributes flash,
            @PathVariable Long id,
            @RequestParam String formToken,
            @RequestParam boolean active) {

        return perform(
                request, flash, formToken,
                "/admin/categories",
                "Category status updated.",
                jwt -> api.put(
                        jwt,
                        "/api/admin/categories/" + id + "/status",
                        Map.of("active", active)));
    }

    // -----------------------------
    // CUSTOMER AND WORKER DIRECTORY
    // -----------------------------

    @GetMapping("/directory")
    public String directory(
            HttpServletRequest request,
            Model model) {

        String jwt = adminToken(request);

        if (jwt == null) {
            return "redirect:/login";
        }

        preparePage(request, model);

        model.addAttribute("customers", List.of());
        model.addAttribute("workers", List.of());

        try {

            model.addAttribute(
                    "customers",
                    api.getList(jwt,
                            "/api/admin/directory/customers"));

            model.addAttribute(
                    "workers",
                    api.getList(jwt,
                            "/api/admin/directory/workers"));

        } catch (RestClientResponseException |
                 ResourceAccessException e) {

            return pageError(
                    e, request, model, "admin_directory");
        }

        return "admin_directory";
    }

    // -----------------------------
    // BOOKING MANAGEMENT
    // -----------------------------

    @GetMapping("/bookings")
    public String bookings(
            HttpServletRequest request,
            Model model) {

        String jwt = adminToken(request);

        if (jwt == null) {
            return "redirect:/login";
        }

        preparePage(request, model);
        model.addAttribute("bookings", List.of());

        try {

            model.addAttribute(
                    "bookings",
                    api.getList(jwt,
                            "/api/admin/bookings"));

        } catch (RestClientResponseException |
                 ResourceAccessException e) {

            return pageError(
                    e, request, model, "admin_bookings");
        }

        return "admin_bookings";
    }

    @PostMapping("/bookings/{id}/retry")
    public String retryBooking(
            HttpServletRequest request,
            RedirectAttributes flash,
            @PathVariable Long id,
            @RequestParam String formToken) {

        return perform(
                request, flash, formToken,
                "/admin/bookings",
                "Assignment retry completed. Check the "
                        + "booking status for the result.",
                jwt -> api.put(
                        jwt,
                        "/api/admin/bookings/"
                        + id + "/retry-assignment"));
    }
}
