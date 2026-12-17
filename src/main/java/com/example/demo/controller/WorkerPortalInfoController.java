
package com.example.demo.controller;

import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.example.demo.entity.ServiceCategory;
import com.example.demo.entity.User;
import com.example.demo.entity.Worker;
import com.example.demo.repository.ServiceCategoryRepository;
import com.example.demo.repository.WorkerRepository;

@RestController
@RequestMapping("/api/workers/portal")
public class WorkerPortalInfoController {

    private final WorkerRepository workerRepository;
    private final ServiceCategoryRepository categoryRepository;

    public WorkerPortalInfoController(
            WorkerRepository workerRepository,
            ServiceCategoryRepository categoryRepository) {

        this.workerRepository = workerRepository;
        this.categoryRepository = categoryRepository;
    }

    @GetMapping("/profile")
    @Transactional(readOnly = true)
    public Map<String, Object> getProfile(
            @AuthenticationPrincipal User user) {

        Worker worker = workerRepository
                .findByUser_UserId(user.getUserId())
                .orElseThrow(() ->
                        new NoSuchElementException(
                                "Worker profile not found"));

        Map<String, Object> profile = new LinkedHashMap<>();

        profile.put("workerId", worker.getWorkerId());
        profile.put("fullName", user.getFullName());
        profile.put("email", user.getEmail());
        profile.put("mobile", user.getMobile());

        profile.put("city", worker.getCity());
        profile.put("state", worker.getState());
        profile.put("pincode", worker.getPincode());

        profile.put("experienceYears",
                worker.getExperienceYears());
        profile.put("description",
                worker.getDescription());

        profile.put("verificationStatus",
                worker.getVerificationStatus().name());

        profile.put("availabilityStatus",
                worker.getAvailabilityStatus().name());

        profile.put("rejectionReason",
                worker.getRejectionReason());

        return profile;
    }

    @GetMapping("/categories")
    public List<Map<String, Object>> getCategories() {

        return categoryRepository.findByIsActiveTrue()
                .stream()
                .sorted(Comparator.comparing(
                        ServiceCategory::getCategoryName))
                .map(category -> Map.<String, Object>of(
                        "categoryId", category.getCategoryId(),
                        "categoryName", category.getCategoryName()))
                .toList();
    }
}
