
package com.example.demo.service;

import java.io.IOException;
import java.util.List;
import java.util.Map;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestClient;
import org.springframework.web.multipart.MultipartFile;

@Service
public class WorkerApiClient {

    private static final ParameterizedTypeReference<
            List<Map<String, Object>>> LIST_TYPE =
            new ParameterizedTypeReference<>() {};

    private static final ParameterizedTypeReference<
            Map<String, Object>> MAP_TYPE =
            new ParameterizedTypeReference<>() {};

    private final RestClient client;

    public WorkerApiClient(
            @Value("${serviceconnect.backend.base-url}")
            String backendUrl) {

        this.client = RestClient.builder()
                .baseUrl(backendUrl)
                .build();
    }

    // GET: Retrieve one JSON object.
    public Map<String, Object> getObject(
            String token,
            String path) {

        return client.get()
                .uri(path)
                .headers(h -> h.setBearerAuth(token))
                .retrieve()
                .body(MAP_TYPE);
    }

    // GET: Retrieve a list of JSON objects.
    public List<Map<String, Object>> getList(
            String token,
            String path) {

        return client.get()
                .uri(path)
                .headers(h -> h.setBearerAuth(token))
                .retrieve()
                .body(LIST_TYPE);
    }

    // POST: Send JSON data.
    public void post(
            String token,
            String path,
            Map<String, ?> data) {

        client.post()
                .uri(path)
                .headers(h -> h.setBearerAuth(token))
                .contentType(MediaType.APPLICATION_JSON)
                .body(data)
                .retrieve()
                .toBodilessEntity();
    }

    // PUT: Update using JSON data.
    public void put(
            String token,
            String path,
            Map<String, ?> data) {

        client.put()
                .uri(path)
                .headers(h -> h.setBearerAuth(token))
                .contentType(MediaType.APPLICATION_JSON)
                .body(data)
                .retrieve()
                .toBodilessEntity();
    }

    // PUT: Update without a request body.
    public void put(
            String token,
            String path) {

        client.put()
                .uri(path)
                .headers(h -> h.setBearerAuth(token))
                .retrieve()
                .toBodilessEntity();
    }

    // DELETE: Remove an existing record.
    public void delete(
            String token,
            String path) {

        client.delete()
                .uri(path)
                .headers(h -> h.setBearerAuth(token))
                .retrieve()
                .toBodilessEntity();
    }

    // POST: Upload a worker identity document.
    public void uploadDocument(
            String token,
            String documentType,
            String aadhaarLastFour,
            MultipartFile file) throws IOException {

        // Step 1: Check whether a file was selected.
        if (file == null || file.isEmpty()) {

            throw new IllegalArgumentException(
                    "Please select a document.");
        }

        // Step 2: Limit uploaded file size to 5 MB.
        if (file.getSize() > 5L * 1024 * 1024) {

            throw new IllegalArgumentException(
                    "Document must not exceed 5 MB.");
        }

        // Step 3: Create a standard multipart request.
        MultiValueMap<String, Object> parts =
                new LinkedMultiValueMap<>();

        // Step 4: Add the document type.
        parts.add("documentType", documentType);

        // Step 5: Add optional Aadhaar last four digits.
        if (aadhaarLastFour != null
                && !aadhaarLastFour.isBlank()) {

            parts.add(
                    "aadhaarLastFour",
                    aadhaarLastFour.trim());
        }

        // Step 6: Convert the file to a Spring Resource.
        ByteArrayResource resource =
                new ByteArrayResource(file.getBytes()) {

                    @Override
                    public String getFilename() {

                        return "verification-document";
                    }
                };

        // Step 7: Add headers for the file part.
        HttpHeaders fileHeaders = new HttpHeaders();

        fileHeaders.setContentType(
                MediaType.APPLICATION_OCTET_STREAM);

        HttpEntity<ByteArrayResource> filePart =
                new HttpEntity<>(
                        resource,
                        fileHeaders);

        // Step 8: Add the file under the exact backend field name.
        parts.add("file", filePart);

        // Step 9: Send the file to the backend using JWT.
        client.post()
                .uri("/api/workers/documents")
                .headers(h -> h.setBearerAuth(token))
                .contentType(MediaType.MULTIPART_FORM_DATA)
                .body(parts)
                .retrieve()
                .toBodilessEntity();
    }
}
