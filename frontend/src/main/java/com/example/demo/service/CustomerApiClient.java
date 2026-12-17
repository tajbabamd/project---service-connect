
package com.example.demo.service;

import java.util.List;
import java.util.Map;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

@Service
public class CustomerApiClient {

    private static final ParameterizedTypeReference<
            List<Map<String, Object>>> LIST_OF_MAPS =
            new ParameterizedTypeReference<>() {};

    private final RestClient client;

    public CustomerApiClient(
            @Value("${serviceconnect.backend.base-url}")
            String backendUrl) {

        this.client = RestClient.builder()
                .baseUrl(backendUrl)
                .build();
    }

    // Get all saved customer addresses.
    public List<Map<String, Object>> getAddresses(String token) {

        return client.get()
                .uri("/api/customers/addresses")
                .headers(h -> h.setBearerAuth(token))
                .retrieve()
                .body(LIST_OF_MAPS);
    }

    // Add a new customer address.
    public void addAddress(
            String token, Map<String, String> details) {

        client.post()
                .uri("/api/customers/addresses")
                .headers(h -> h.setBearerAuth(token))
                .contentType(MediaType.APPLICATION_JSON)
                .body(details)
                .retrieve()
                .toBodilessEntity();
    }

    // Update an existing address.
    public void updateAddress(
            String token,
            Long addressId,
            Map<String, String> details) {

        client.put()
                .uri("/api/customers/addresses/{id}", addressId)
                .headers(h -> h.setBearerAuth(token))
                .contentType(MediaType.APPLICATION_JSON)
                .body(details)
                .retrieve()
                .toBodilessEntity();
    }

    // Make an address the default.
    public void setDefaultAddress(
            String token, Long addressId) {

        client.put()
                .uri("/api/customers/addresses/{id}/default",
                        addressId)
                .headers(h -> h.setBearerAuth(token))
                .retrieve()
                .toBodilessEntity();
    }

    // Delete an address.
    public void deleteAddress(
            String token, Long addressId) {

        client.delete()
                .uri("/api/customers/addresses/{id}", addressId)
                .headers(h -> h.setBearerAuth(token))
                .retrieve()
                .toBodilessEntity();
    }

    // Get active service categories.
    public List<Map<String, Object>> getCategories(
            String token) {

        return client.get()
                .uri("/api/customers/categories")
                .headers(h -> h.setBearerAuth(token))
                .retrieve()
                .body(LIST_OF_MAPS);
    }

    // Search available workers.
    public List<Map<String, Object>> searchWorkers(
            String token,
            Long addressId,
            Long categoryId,
            String start,
            String end) {

        return client.get()
                .uri(builder -> builder
                        .path("/api/customers/workers/search")
                        .queryParam("addressId", addressId)
                        .queryParam("categoryId", categoryId)
                        .queryParam("start", start)
                        .queryParam("end", end)
                        .build())
                .headers(h -> h.setBearerAuth(token))
                .retrieve()
                .body(LIST_OF_MAPS);
    }

    // Get the customer's booking history.
    public List<Map<String, Object>> getBookings(
            String token) {

        return client.get()
                .uri("/api/customers/bookings")
                .headers(h -> h.setBearerAuth(token))
                .retrieve()
                .body(LIST_OF_MAPS);
    }

    // Create a booking.
    public Map<?, ?> createBooking(
            String token,
            Map<String, Object> details) {

        return client.post()
                .uri("/api/customers/bookings")
                .headers(h -> h.setBearerAuth(token))
                .contentType(MediaType.APPLICATION_JSON)
                .body(details)
                .retrieve()
                .body(Map.class);
    }

    // Cancel a booking.
    public void cancelBooking(
            String token,
            Long bookingId,
            String reason) {

        client.put()
                .uri("/api/customers/bookings/{id}/cancel",
                        bookingId)
                .headers(h -> h.setBearerAuth(token))
                .contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("reason",
                        reason == null ? "" : reason))
                .retrieve()
                .toBodilessEntity();
    }
}
