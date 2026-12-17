
package com.example.demo.controller;

import java.io.IOException;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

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
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import com.example.demo.service.WorkerApiClient;

@Controller
@RequestMapping("/worker")
public class WorkerPortalController {

    private final WorkerApiClient api;

    public WorkerPortalController(WorkerApiClient api) {
        this.api = api;
    }

    // Get the worker JWT from the frontend session.
    private String token(HttpServletRequest request) {

        HttpSession session = request.getSession(false);

        if (session == null ||
                !"WORKER".equals(session.getAttribute("role"))) {
            return null;
        }

        Object value = session.getAttribute("jwtToken");

        if (value instanceof String jwt && !jwt.isBlank()) {
            return jwt;
        }

        return null;
    }

    private void clearSession(HttpServletRequest request) {

        HttpSession session = request.getSession(false);

        if (session != null) {
            session.invalidate();
        }
    }

    private boolean isExpired(RestClientResponseException e) {

        return e.getStatusCode().value() == 401;
    }

    private String message(Exception e) {

        if (e instanceof ResourceAccessException) {
            return "Cannot connect to backend on port 8090.";
        }

        if (e instanceof RestClientResponseException response) {

            String body = response.getResponseBodyAsString();

            if (body != null &&
                    !body.isBlank() &&
                    !body.stripLeading().startsWith("{") &&
                    !body.stripLeading().startsWith("<")) {

                return body.length() <= 300
                        ? body
                        : body.substring(0, 300);
            }

            return "Request failed (HTTP "
                    + response.getStatusCode().value() + ").";
        }

        return "Unable to complete the request.";
    }

    // Reusable helper for submitting worker actions.
    private String perform(
            HttpServletRequest request,
            RedirectAttributes flash,
            String returnUrl,
            String success,
            Consumer<String> action) {

        String jwt = token(request);

        if (jwt == null) {
            return "redirect:/login";
        }

        try {

            action.accept(jwt);

            flash.addFlashAttribute("success", success);

        } catch (RestClientResponseException e) {

            if (isExpired(e)) {
                clearSession(request);
                return "redirect:/login?expired";
            }

            flash.addFlashAttribute("error", message(e));

        } catch (ResourceAccessException e) {

            flash.addFlashAttribute("error", message(e));
        }

        return "redirect:" + returnUrl;
    }

    // ---------------------------------
    // WORKER DASHBOARD
    // ---------------------------------

    @GetMapping("/dashboard")
    public String dashboard(
            HttpServletRequest request,
            Model model) {

        String jwt = token(request);

        if (jwt == null) {
            return "redirect:/login";
        }

        try {

            model.addAttribute("profile",
                    api.getObject(
                            jwt,
                            "/api/workers/portal/profile"));

            return "worker_dashboard";

        } catch (RestClientResponseException e) {

            if (isExpired(e)) {
                clearSession(request);
                return "redirect:/login?expired";
            }

            model.addAttribute("error", message(e));

        } catch (ResourceAccessException e) {

            model.addAttribute("error", message(e));
        }

        return "worker_dashboard";
    }

    // ---------------------------------
    // WORKER MANAGEMENT PAGE
    // ---------------------------------

    @GetMapping("/manage")
    public String manage(
            HttpServletRequest request,
            Model model) {

        String jwt = token(request);

        if (jwt == null) {
            return "redirect:/login";
        }

        model.addAttribute("categories", List.of());
        model.addAttribute("skills", List.of());
        model.addAttribute("areas", List.of());
        model.addAttribute("schedules", List.of());
        model.addAttribute("timeOff", List.of());
        model.addAttribute("documents", List.of());

        try {

            model.addAttribute("categories",
                    api.getList(jwt,
                            "/api/workers/portal/categories"));

            model.addAttribute("skills",
                    api.getList(jwt,
                            "/api/workers/skills"));

            model.addAttribute("areas",
                    api.getList(jwt,
                            "/api/workers/service-areas"));

            model.addAttribute("schedules",
                    api.getList(jwt,
                            "/api/workers/availability"));

            model.addAttribute("timeOff",
                    api.getList(jwt,
                            "/api/workers/time-off"));

            model.addAttribute("documents",
                    api.getList(jwt,
                            "/api/workers/documents"));

        } catch (RestClientResponseException e) {

            if (isExpired(e)) {
                clearSession(request);
                return "redirect:/login?expired";
            }

            model.addAttribute("error", message(e));

        } catch (ResourceAccessException e) {

            model.addAttribute("error", message(e));
        }

        return "worker_manage";
    }

    // ---------------------------------
    // UPDATE GENERAL AVAILABILITY
    // ---------------------------------

    @PostMapping("/status")
    public String updateStatus(
            HttpServletRequest request,
            RedirectAttributes flash,
            @RequestParam String availabilityStatus) {

        return perform(
                request, flash,
                "/worker/dashboard",
                "Availability status updated.",
                jwt -> api.put(
                        jwt,
                        "/api/workers/availability-status",
                        Map.of(
                                "availabilityStatus",
                                availabilityStatus)));
    }

    // ---------------------------------
    // SKILLS
    // ---------------------------------

    @PostMapping("/skills")
    public String addSkill(
            HttpServletRequest request,
            RedirectAttributes flash,
            @RequestParam Long categoryId,
            @RequestParam(defaultValue = "")
                    String skillDescription) {

        return perform(
                request, flash,
                "/worker/manage",
                "Skill added successfully.",
                jwt -> api.post(
                        jwt,
                        "/api/workers/skills",
                        Map.of(
                                "categoryId", categoryId,
                                "skillDescription",
                                skillDescription)));
    }

    @PostMapping("/skills/{id}/delete")
    public String deleteSkill(
            HttpServletRequest request,
            RedirectAttributes flash,
            @PathVariable Long id) {

        return perform(
                request, flash,
                "/worker/manage",
                "Skill removed.",
                jwt -> api.delete(
                        jwt,
                        "/api/workers/skills/" + id));
    }

    // ---------------------------------
    // SERVICE AREAS
    // ---------------------------------

    @PostMapping("/areas")
    public String addArea(
            HttpServletRequest request,
            RedirectAttributes flash,
            @RequestParam String city,
            @RequestParam String state,
            @RequestParam String pincode) {

        return perform(
                request, flash,
                "/worker/manage",
                "Service area added.",
                jwt -> api.post(
                        jwt,
                        "/api/workers/service-areas",
                        Map.of(
                                "city", city,
                                "state", state,
                                "pincode", pincode)));
    }

    @PostMapping("/areas/{id}/delete")
    public String deleteArea(
            HttpServletRequest request,
            RedirectAttributes flash,
            @PathVariable Long id) {

        return perform(
                request, flash,
                "/worker/manage",
                "Service area removed.",
                jwt -> api.delete(
                        jwt,
                        "/api/workers/service-areas/" + id));
    }

    // ---------------------------------
    // WEEKLY WORKING HOURS
    // ---------------------------------

    @PostMapping("/schedules")
    public String addSchedule(
            HttpServletRequest request,
            RedirectAttributes flash,
            @RequestParam Integer dayOfWeek,
            @RequestParam String startTime,
            @RequestParam String endTime) {

        return perform(
                request, flash,
                "/worker/manage",
                "Working hours added.",
                jwt -> api.post(
                        jwt,
                        "/api/workers/availability",
                        Map.of(
                                "dayOfWeek", dayOfWeek,
                                "startTime", startTime,
                                "endTime", endTime)));
    }

    @PostMapping("/schedules/{id}/delete")
    public String deleteSchedule(
            HttpServletRequest request,
            RedirectAttributes flash,
            @PathVariable Long id) {

        return perform(
                request, flash,
                "/worker/manage",
                "Working hours removed.",
                jwt -> api.delete(
                        jwt,
                        "/api/workers/availability/" + id));
    }

    // ---------------------------------
    // TIME OFF
    // ---------------------------------

    @PostMapping("/time-off")
    public String addTimeOff(
            HttpServletRequest request,
            RedirectAttributes flash,
            @RequestParam String startDatetime,
            @RequestParam String endDatetime,
            @RequestParam(defaultValue = "") String reason) {

        return perform(
                request, flash,
                "/worker/manage",
                "Time off added.",
                jwt -> api.post(
                        jwt,
                        "/api/workers/time-off",
                        Map.of(
                                "startDatetime", startDatetime,
                                "endDatetime", endDatetime,
                                "reason", reason)));
    }

    @PostMapping("/time-off/{id}/delete")
    public String deleteTimeOff(
            HttpServletRequest request,
            RedirectAttributes flash,
            @PathVariable Long id) {

        return perform(
                request, flash,
                "/worker/manage",
                "Time off removed.",
                jwt -> api.delete(
                        jwt,
                        "/api/workers/time-off/" + id));
    }

    // ---------------------------------
    // IDENTITY DOCUMENT UPLOAD
    // ---------------------------------

    @PostMapping("/documents")
    public String uploadDocument(
            HttpServletRequest request,
            RedirectAttributes flash,
            @RequestParam String documentType,
            @RequestParam(defaultValue = "")
                    String aadhaarLastFour,
            @RequestParam("file") MultipartFile file) {

        String jwt = token(request);

        if (jwt == null) {
            return "redirect:/login";
        }

        try {

            if (file.isEmpty()) {
                flash.addFlashAttribute(
                        "error", "Choose a document.");
                return "redirect:/worker/manage";
            }

            if (file.getSize() > 5L * 1024 * 1024) {
                flash.addFlashAttribute(
                        "error", "File must be 5 MB or smaller.");
                return "redirect:/worker/manage";
            }

            api.uploadDocument(
                    jwt,
                    documentType,
                    aadhaarLastFour,
                    file);

            flash.addFlashAttribute(
                    "success",
                    "Document uploaded. Verification is pending.");

        } catch (RestClientResponseException e) {

            if (isExpired(e)) {
                clearSession(request);
                return "redirect:/login?expired";
            }

            flash.addFlashAttribute("error", message(e));

        } catch (IOException | IllegalArgumentException e) {

            flash.addFlashAttribute(
                    "error", "Unable to process the document.");

        } catch (ResourceAccessException e) {

            flash.addFlashAttribute("error", message(e));
        }

        return "redirect:/worker/manage";
    }

    // ---------------------------------
    // ASSIGNED BOOKINGS
    // ---------------------------------

    @GetMapping("/bookings")
    public String bookings(
            HttpServletRequest request,
            Model model) {

        String jwt = token(request);

        if (jwt == null) {
            return "redirect:/login";
        }

        model.addAttribute("bookings", List.of());

        try {

            model.addAttribute("bookings",
                    api.getList(
                            jwt,
                            "/api/workers/bookings"));

        } catch (RestClientResponseException e) {

            if (isExpired(e)) {
                clearSession(request);
                return "redirect:/login?expired";
            }

            model.addAttribute("error", message(e));

        } catch (ResourceAccessException e) {

            model.addAttribute("error", message(e));
        }

        return "worker_bookings";
    }

    @PostMapping("/bookings/{id}/start")
    public String startBooking(
            HttpServletRequest request,
            RedirectAttributes flash,
            @PathVariable Long id) {

        return perform(
                request, flash,
                "/worker/bookings",
                "Booking marked IN_PROGRESS.",
                jwt -> api.put(
                        jwt,
                        "/api/workers/bookings/"
                        + id + "/start"));
    }

    @PostMapping("/bookings/{id}/complete")
    public String completeBooking(
            HttpServletRequest request,
            RedirectAttributes flash,
            @PathVariable Long id) {

        return perform(
                request, flash,
                "/worker/bookings",
                "Booking marked COMPLETED.",
                jwt -> api.put(
                        jwt,
                        "/api/workers/bookings/"
                        + id + "/complete"));
    }
}
