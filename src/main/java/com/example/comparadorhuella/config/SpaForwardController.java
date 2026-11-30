package com.example.comparadorhuella.config;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

/**
 * Forwards Vue Router history paths to index.html so refreshing deep links
 * inside the bundled Spring Boot fat JAR renders the SPA seamlessly.
 */
@Controller
public class SpaForwardController {

    @GetMapping({
        "/datasets",
        "/augment",
        "/compare",
        "/search",
        "/experiments",
        "/cicd"
    })
    public String forwardSpaRoutes() {
        return "forward:/index.html";
    }
}
