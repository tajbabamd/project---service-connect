
package com.example.demo.controller;

import java.util.Map;
import java.util.UUID;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;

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
public class LoginController {

    private final RestClient restClient;

    public LoginController(
            @Value("${serviceconnect.backend.base-url}")
            String backendUrl) {

        restClient = RestClient.builder()
                .baseUrl(backendUrl)
                .build();
    }

    @GetMapping("/login")
    public String showLogin() {
        return "login";
    }

    @PostMapping("/login")
    public String login(
            @RequestParam String email,
            @RequestParam String password,
            HttpServletRequest request,
            Model model) {

        try {

            Map<String, String> loginData = Map.of(
                    "email", email,
                    "password", password);

            Map<?, ?> response = restClient.post()
                    .uri("/api/auth/login")
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(loginData)
                    .retrieve()
                    .body(Map.class);

            if (response == null) {
                model.addAttribute(
                        "error", "Empty backend response.");
                return "login";
            }

            String role = (String) response.get("role");
            String token = (String) response.get("token");

            if (token == null || token.isBlank()) {
                model.addAttribute(
                        "error", "Login token not received.");
                return "login";
            }

            if (!"CUSTOMER".equals(role)
                    && !"WORKER".equals(role)
                    && !"ADMIN".equals(role)) {

                model.addAttribute(
                        "error", "Unsupported user role.");
                return "login";
            }

            HttpSession previousSession =
                    request.getSession(false);

            if (previousSession != null) {
                previousSession.invalidate();
            }

            HttpSession session =
                    request.getSession(true);

            session.setAttribute(
                    "userId", response.get("userId"));

            session.setAttribute(
                    "fullName", response.get("fullName"));

            session.setAttribute("role", role);
            session.setAttribute("jwtToken", token);

            session.setMaxInactiveInterval(30 * 60);

            if ("ADMIN".equals(role)) {

                // Used to protect admin action forms.
                session.setAttribute(
                        "adminFormToken",
                        UUID.randomUUID().toString());

                return "redirect:/admin/dashboard";
            }

            if ("WORKER".equals(role)) {
                return "redirect:/worker/dashboard";
            }

            return "redirect:/customer/dashboard";

        } catch (RestClientResponseException e) {

            String message = e.getResponseBodyAsString();

            model.addAttribute(
                    "error",
                    message.isBlank()
                            ? "Invalid login details."
                            : message);

            return "login";

        } catch (ResourceAccessException e) {

            model.addAttribute(
                    "error",
                    "Backend is unavailable on port 8090.");

            return "login";
        }
    }

    @PostMapping("/logout")
    public String logout(HttpServletRequest request) {

        HttpSession session = request.getSession(false);

        if (session != null) {
            session.invalidate();
        }

        return "redirect:/login?logout";
    }
}
