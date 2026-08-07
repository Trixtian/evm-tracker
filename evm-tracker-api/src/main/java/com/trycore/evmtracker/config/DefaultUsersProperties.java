package com.trycore.evmtracker.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import com.trycore.evmtracker.common.SecurityConstants;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

/**
 * Bootstrap credentials, supplied only through environment variables.
 * Nothing here has a hard-coded default: a missing variable fails startup with a clear message
 * instead of silently creating an account with a well-known password.
 */
@Getter
@Setter
@Validated
@ConfigurationProperties(prefix = "security.default-users")
public class DefaultUsersProperties {

    @Valid
    private Credentials admin = new Credentials();

    @Valid
    private Credentials gestor = new Credentials();

    @Getter
    @Setter
    public static class Credentials {

        @NotBlank(message = "A default username must be provided through the environment")
        private String username;

        @NotBlank(message = "A default password must be provided through the environment")
        @Size(min = SecurityConstants.PASSWORD_MIN_LENGTH,
                message = "Default passwords must be at least {min} characters long")
        private String password;

        private String fullName;
    }
}
