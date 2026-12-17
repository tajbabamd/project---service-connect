
package com.example.demo.controller;

import java.util.Comparator;
import java.util.List;
import java.util.Map;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.example.demo.entity.ServiceCategory;
import com.example.demo.repository.ServiceCategoryRepository;

@RestController
@RequestMapping("/api/customers/categories")
public class CustomerCategoryController {

    private final ServiceCategoryRepository categoryRepository;

    public CustomerCategoryController(
            ServiceCategoryRepository categoryRepository) {

        this.categoryRepository = categoryRepository;
    }

    @GetMapping
    public List<Map<String, Object>> getActiveCategories() {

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
