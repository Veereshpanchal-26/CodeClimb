package com.codearena.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.client.RestClient;

/**
 * AppConfig
 * 
 * Provides utility beans across the CodeArena application.
 * Defines the BCryptPasswordEncoder bean used for cryptographic password hashing
 * and the RestClient.Builder used for outbound HTTP services.
 */
@Configuration
public class AppConfig {

    /**
     * Exposes BCryptPasswordEncoder as a Spring-managed bean.
     * Uses the BCrypt strong hashing algorithm with default 10-round work factor.
     */
    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    /**
     * Exposes RestClient.Builder as a Spring-managed bean for outbound HTTP integrations.
     */
    @Bean
    public RestClient.Builder restClientBuilder() {
        return RestClient.builder();
    }
}

