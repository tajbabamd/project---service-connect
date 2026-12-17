
package com.example.demo.service;

import java.util.List;
import java.util.Map;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.ResponseEntity;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

@Service
public class AdminApiClient {

    private static final ParameterizedTypeReference<
            List<Map<String, Object>>> LIST_TYPE =
            new ParameterizedTypeReference<>() {};

    private final RestClient client;

    public AdminApiClient(
            @Value("${serviceconnect.backend.base-url}")
            String backendUrl) {

        this.client = RestClient.builder()
                .baseUrl(backendUrl)
                .build();
    }

    public List<Map<String, Object>> getList(
            String token, String path) {

        List<Map<String, Object>> result = client.get()
                .uri(path)
                .headers(h -> h.setBearerAuth(token))
                .retrieve()
                .body(LIST_TYPE);

        return result == null ? List.of() : result;
    }

    public void post(
            String token,
            String path,
            Map<String, ?> body) {

        client.post()
                .uri(path)
                .headers(h -> h.setBearerAuth(token))
                .contentType(MediaType.APPLICATION_JSON)
                .body(body)
                .retrieve()
                .toBodilessEntity();
    }

    public void put(
            String token,
            String path) {

        client.put()
                .uri(path)
                .headers(h -> h.setBearerAuth(token))
                .retrieve()
                .toBodilessEntity();
    }

    public void put(
            String token,
            String path,
            Map<String, ?> body) {

        client.put()
                .uri(path)
                .headers(h -> h.setBearerAuth(token))
                .contentType(MediaType.APPLICATION_JSON)
                .body(body)
                .retrieve()
                .toBodilessEntity();
    }

    public ResponseEntity<byte[]> downloadDocument(
            String token,
            Long documentId) {

        return client.get()
                .uri("/api/admin/documents/{id}/file",
                        documentId)
                .headers(h -> h.setBearerAuth(token))
                .retrieve()
                .toEntity(byte[].class);
    }
}
