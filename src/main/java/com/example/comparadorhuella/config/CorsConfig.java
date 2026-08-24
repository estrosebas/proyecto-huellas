package com.example.comparadorhuella.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.lang.NonNull;
import org.springframework.web.servlet.config.annotation.CorsRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@Configuration
public class CorsConfig implements WebMvcConfigurer {

    @Override
    public void addCorsMappings(@NonNull CorsRegistry registry) {
        registry.addMapping("/**")
            .allowedOrigins(
            "http://localhost:5173",
            "https://huellas.filin.pe",
            "https://filin.pe",
            "https://ff.filin.pe",
            "https://ffdev.filin.pe",
            "https://ffhype.filin.pe",
            "https://ffvibe.filin.pe")
            .allowedMethods("GET", "POST", "PUT", "DELETE", "OPTIONS")
            .allowedHeaders("*")
            .allowedHeaders("*")
            .allowCredentials(true)
            .maxAge(3600);
    }
}