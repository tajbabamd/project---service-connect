
package com.example.demo.controller;

import java.util.Map;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;
import org.springframework.web.client.ResourceAccessException;

@Controller
public class CustomerRegistrationController {

    private final RestClient restClient;

    public CustomerRegistrationController(
            @Value("${serviceconnect.backend.base-url}")
            String backendUrl) {

        this.restClient = RestClient.builder()
                .baseUrl(backendUrl)
                .build();
    }

    @PostMapping("/register/customer")
    public String registerCustomer(
            @RequestParam String fullName,
            @RequestParam String email,
            @RequestParam String mobile,
            @RequestParam String password,
            @RequestParam String confirmPassword,
            @RequestParam String city,
            @RequestParam String state,
            @RequestParam String pincode,
            Model model) {

        if (!password.equals(confirmPassword)) {
            model.addAttribute("error", "Passwords do not match");
            return "customer_register";
        }

        Map<String, String> request = Map.of(
                "fullName", fullName,
                "email", email,
                "mobile", mobile,
                "password", password,
                "city", city,
                "state", state,
                "pincode", pincode
        );

        try {
            String response = restClient.post()
                    .uri("/api/customers/register")
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(request)
                    .retrieve()
                    .body(String.class);

            model.addAttribute("success", response);

        } catch (RestClientResponseException e) {
            model.addAttribute("error", e.getResponseBodyAsString());

        } catch (ResourceAccessException e) {
            model.addAttribute("error",
                    "Cannot connect to backend. Check port 8090.");
        }

        return "customer_register";
    }
}
