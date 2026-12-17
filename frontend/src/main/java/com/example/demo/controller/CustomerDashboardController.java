
package com.example.demo.controller;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

@Controller
public class CustomerDashboardController {

    @GetMapping("/customer/dashboard")
    public String dashboard(
            HttpServletRequest request,
            Model model) {

        HttpSession session = request.getSession(false);

        if (session == null) {
            return "redirect:/login";
        }

        if (!"CUSTOMER".equals(
                session.getAttribute("role"))
                || session.getAttribute("jwtToken") == null) {

            return "redirect:/login";
        }

        model.addAttribute("fullName",
                session.getAttribute("fullName"));

        return "customer_dashboard";
    }
}
