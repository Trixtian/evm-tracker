package com.trycore.evmtracker.security;

import java.time.Duration;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

/**
 * JWT settings, supplied through environment variables. Validated at startup so a missing
 * or too-short secret fails immediately with a readable message instead of at the first login.
 */
@Getter
@Setter
@Validated
@ConfigurationProperties(prefix = "security.jwt")
public class JwtProperties {

    /** HS256 requires at least 256 bits of key material, which is 32 ASCII characters. */
    private static final int MINIMUM_SECRET_LENGTH = 32;

    @NotBlank(message = "JWT_SECRET must be provided")
    @Size(min = MINIMUM_SECRET_LENGTH,
            message = "JWT_SECRET must be at least {min} characters long for HS256")
    private String secret;

    @NotNull
    private Duration expiration = Duration.ofHours(8);

    @NotBlank
    private String issuer = "evm-tracker";
}
