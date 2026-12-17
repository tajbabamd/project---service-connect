
package com.example.demo.controller;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.data.domain.Sort;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.example.demo.entity.Customer;
import com.example.demo.entity.Worker;
import com.example.demo.repository.CustomerRepository;
import com.example.demo.repository.WorkerRepository;

@RestController
@RequestMapping("/api/admin/directory")
public class AdminDirectoryController {

    private final CustomerRepository customerRepository;
    private final WorkerRepository workerRepository;

    public AdminDirectoryController(
            CustomerRepository customerRepository,
            WorkerRepository workerRepository) {

        this.customerRepository = customerRepository;
        this.workerRepository = workerRepository;
    }

    @GetMapping("/customers")
    @Transactional(readOnly = true)
    public List<Map<String, Object>> getCustomers() {

        List<Map<String, Object>> results =
                new ArrayList<>();

        List<Customer> customers = customerRepository.findAll(
                Sort.by(Sort.Direction.DESC, "customerId"));

        for (Customer customer : customers) {

            Map<String, Object> row =
                    new LinkedHashMap<>();

            row.put("customerId",
                    customer.getCustomerId());

            row.put("userId",
                    customer.getUser().getUserId());

            row.put("fullName",
                    customer.getUser().getFullName());

            row.put("email",
                    customer.getUser().getEmail());

            row.put("mobile",
                    customer.getUser().getMobile());

            row.put("city", customer.getCity());
            row.put("state", customer.getState());
            row.put("pincode", customer.getPincode());

            row.put("accountStatus",
                    customer.getUser()
                            .getAccountStatus().name());

            results.add(row);
        }

        return results;
    }

    @GetMapping("/workers")
    @Transactional(readOnly = true)
    public List<Map<String, Object>> getWorkers() {

        List<Map<String, Object>> results =
                new ArrayList<>();

        List<Worker> workers = workerRepository.findAll(
                Sort.by(Sort.Direction.DESC, "workerId"));

        for (Worker worker : workers) {

            Map<String, Object> row =
                    new LinkedHashMap<>();

            row.put("workerId", worker.getWorkerId());

            row.put("userId",
                    worker.getUser().getUserId());

            row.put("fullName",
                    worker.getUser().getFullName());

            row.put("email",
                    worker.getUser().getEmail());

            row.put("mobile",
                    worker.getUser().getMobile());

            row.put("city", worker.getCity());
            row.put("state", worker.getState());
            row.put("pincode", worker.getPincode());

            row.put("experienceYears",
                    worker.getExperienceYears());

            row.put("verificationStatus",
                    worker.getVerificationStatus().name());

            row.put("availabilityStatus",
                    worker.getAvailabilityStatus().name());

            row.put("accountStatus",
                    worker.getUser()
                            .getAccountStatus().name());

            row.put("rejectionReason",
                    worker.getRejectionReason());

            results.add(row);
        }

        return results;
    }
}
