package com.trycore.evmtracker.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiConfiguration {

    private static final String API_TITLE = "EVM Tracker API";
    private static final String API_VERSION = "1.0.0";
    private static final String API_DESCRIPTION =
            "Earned Value Management indicator calculation and project tracking endpoints.";

    @Bean
    public OpenAPI evmTrackerOpenApi() {
        return new OpenAPI().info(new Info()
                .title(API_TITLE)
                .version(API_VERSION)
                .description(API_DESCRIPTION));
    }
}
