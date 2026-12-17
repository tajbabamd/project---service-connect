
package com.example.demo.controller;

import java.util.HashMap;
import java.util.Map;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;

@Controller
public class WorkerRegistrationController {

    private final RestClient restClient;

    public WorkerRegistrationController(
            @Value("${serviceconnect.backend.base-url}")
            String backendUrl) {

        this.restClient = RestClient.builder()
                .baseUrl(backendUrl)
                .build();
    }

    @GetMapping("/register/worker")
    public String showRegistrationForm() {

        return "worker_register";
    }

    @PostMapping("/register/worker")
    public String registerWorker(
            @RequestParam String fullName,
            @RequestParam String email,
            @RequestParam String mobile,
            @RequestParam String password,
            @RequestParam String confirmPassword,
            @RequestParam String city,
            @RequestParam String state,
            @RequestParam String pincode,
            @RequestParam Integer experienceYears,
            @RequestParam String description,
            Model model) {

        // Step 1: Validate the entered information.

        if (!password.equals(confirmPassword)) {
            model.addAttribute(
                    "error", "Passwords do not match.");
            return "worker_register";
        }

        if (password.length() < 8) {
            model.addAttribute(
                    "error", "Password must have at least 8 characters.");
            return "worker_register";
        }

        if (!mobile.matches("[0-9]{10}")) {
            model.addAttribute(
                    "error", "Mobile number must contain 10 digits.");
            return "worker_register";
        }

        if (!pincode.matches("[1-9][0-9]{5}")) {
            model.addAttribute(
                    "error", "Enter a valid 6-digit PIN code.");
            return "worker_register";
        }

        if (experienceYears < 0) {
            model.addAttribute(
                    "error", "Experience cannot be negative.");
            return "worker_register";
        }

        // Step 2: Prepare data for the backend DTO.

        Map<String, Object> worker = new HashMap<>();

        worker.put("fullName", fullName.trim());
        worker.put("email", email.trim());
        worker.put("mobile", mobile.trim());
        worker.put("password", password);

        worker.put("city", city.trim());
        worker.put("state", state.trim());
        worker.put("pincode", pincode.trim());

        worker.put("experienceYears", experienceYears);
        worker.put("description", description.trim());

        // Step 3: Send the registration request.

        try {

            String response = restClient.post()
                    .uri("/api/workers/register")
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(worker)
                    .retrieve()
                    .body(String.class);

            model.addAttribute("success", response);

        } catch (RestClientResponseException e) {

            String message = e.getResponseBodyAsString();

            model.addAttribute(
                    "error",
                    message.isBlank()
                            ? "Worker registration failed."
                            : message);

        } catch (ResourceAccessException e) {

            model.addAttribute(
                    "error",
                    "Cannot connect to backend on port 8090.");
        }

        return "worker_register";
    }
}
