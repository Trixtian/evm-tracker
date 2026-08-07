package com.trycore.evmtracker.config;

import java.util.Optional;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.domain.AuditorAware;
import org.springframework.data.jpa.repository.config.EnableJpaAuditing;

import com.trycore.evmtracker.security.AuthenticatedUserProvider;

import lombok.RequiredArgsConstructor;

/** Feeds @CreatedBy and @LastModifiedBy with the username behind the current request. */
@Configuration
@EnableJpaAuditing(auditorAwareRef = "securityAuditorAware")
@RequiredArgsConstructor
public class JpaAuditingConfiguration {

    private final AuthenticatedUserProvider authenticatedUserProvider;

    @Bean
    public AuditorAware<String> securityAuditorAware() {
        return () -> Optional.of(authenticatedUserProvider.currentUsernameOrSystem());
    }
}
