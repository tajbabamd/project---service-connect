
package com.example.demo.controller;

import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import com.example.demo.entity.ServiceCategory;
import com.example.demo.repository.ServiceCategoryRepository;

@RestController
@RequestMapping("/api/admin/categories")
public class AdminCategoryController {

    private final ServiceCategoryRepository repository;

    public AdminCategoryController(
            ServiceCategoryRepository repository) {
        this.repository = repository;
    }

    @GetMapping
    @Transactional(readOnly = true)
    public List<Map<String, Object>> getAllCategories() {

        return repository.findAll(
                Sort.by("categoryName"))
                .stream()
                .map(this::toResponse)
                .toList();
    }

    @PostMapping
    @Transactional
    public ResponseEntity<Map<String, Object>> addCategory(
            @RequestBody Map<String, String> request) {

        String name = clean(
                request.get("categoryName"), 100, true);

        String description = clean(
                request.get("description"), 255, false);

        if (repository.existsByCategoryName(name)) {
            throw new IllegalStateException(
                    "Category already exists");
        }

        ServiceCategory category = new ServiceCategory();

        category.setCategoryName(name);
        category.setDescription(description);
        category.setIsActive(true);

        ServiceCategory saved =
                repository.saveAndFlush(category);

        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(toResponse(saved));
    }

    @PutMapping("/{categoryId}")
    @Transactional
    public Map<String, Object> updateCategory(
            @PathVariable Long categoryId,
            @RequestBody Map<String, String> request) {

        ServiceCategory category = findCategory(categoryId);

        String name = clean(
                request.get("categoryName"), 100, true);

        String description = clean(
                request.get("description"), 255, false);

        category.setCategoryName(name);
        category.setDescription(description);

        return toResponse(
                repository.saveAndFlush(category));
    }

    @PutMapping("/{categoryId}/status")
    @Transactional
    public Map<String, Object> changeStatus(
            @PathVariable Long categoryId,
            @RequestBody Map<String, Boolean> request) {

        Boolean active = request.get("active");

        if (active == null) {
            throw new IllegalArgumentException(
                    "Active status is required");
        }

        ServiceCategory category = findCategory(categoryId);

        category.setIsActive(active);

        return toResponse(
                repository.saveAndFlush(category));
    }

    private ServiceCategory findCategory(Long id) {

        return repository.findById(id)
                .orElseThrow(() ->
                        new NoSuchElementException(
                                "Category not found"));
    }

    private String clean(
            String value, int maxLength, boolean required) {

        String cleaned =
                value == null ? "" : value.trim();

        if (required && cleaned.isBlank()) {
            throw new IllegalArgumentException(
                    "Category name is required");
        }

        if (cleaned.length() > maxLength) {
            throw new IllegalArgumentException(
                    "Field exceeds " + maxLength + " characters");
        }

        return cleaned;
    }

    private Map<String, Object> toResponse(
            ServiceCategory category) {

        return Map.of(
                "categoryId", category.getCategoryId(),
                "categoryName", category.getCategoryName(),
                "description",
                category.getDescription() == null
                        ? ""
                        : category.getDescription(),
                "isActive",
                Boolean.TRUE.equals(category.getIsActive())
        );
    }

    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<String> badRequest(
            IllegalArgumentException e) {

        return ResponseEntity.badRequest()
                .body(e.getMessage());
    }

    @ExceptionHandler(NoSuchElementException.class)
    public ResponseEntity<String> notFound(
            NoSuchElementException e) {

        return ResponseEntity.status(HttpStatus.NOT_FOUND)
                .body(e.getMessage());
    }

    @ExceptionHandler({
            IllegalStateException.class,
            DataIntegrityViolationException.class
    })
    public ResponseEntity<String> conflict(Exception e) {

        return ResponseEntity.status(HttpStatus.CONFLICT)
                .body("Category already exists or conflicts "
                        + "with existing data.");
    }
}
