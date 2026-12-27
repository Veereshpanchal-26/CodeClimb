package com.codearena.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/**
 * WebConfig
 *
 * Centralizes non-security MVC configuration.
 * CORS is configured exclusively in {@link com.codearena.security.SecurityConfig}
 * so there is a single consistent source of truth for allowed origins and credentials.
 */
@Configuration
public class WebConfig implements WebMvcConfigurer {
}
