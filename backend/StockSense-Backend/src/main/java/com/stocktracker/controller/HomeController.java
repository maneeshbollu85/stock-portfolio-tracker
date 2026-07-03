package com.stocktracker.controller;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

/**
 * Phase 1 sanity-check controller.
 *
 * Why this exists:
 * - It proves Thymeleaf templating is wired correctly.
 * - It gives you a visible "it works" page before we add Security/JWT.
 */
@Controller
public class HomeController {

    @GetMapping("/")
    public String home() {
        return "index"; // resolves to src/main/resources/templates/index.html
    }
}