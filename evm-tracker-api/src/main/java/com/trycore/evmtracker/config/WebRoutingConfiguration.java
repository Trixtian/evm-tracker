package com.trycore.evmtracker.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.ViewControllerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/**
 * Forwards unmatched paths to the Angular entry point so client-side routes
 * survive a browser refresh in the single-container deployment.
 */
@Configuration
public class WebRoutingConfiguration implements WebMvcConfigurer {

    private static final String SPA_ENTRY_POINT = "forward:/index.html";
    private static final String SINGLE_SEGMENT_ROUTE_PATTERN = "/{path:[^\\.]*}";
    private static final String NESTED_ROUTE_PATTERN = "/{path:^(?!api|v3|swagger-ui|actuator).*}/**/{subPath:[^\\.]*}";

    @Override
    public void addViewControllers(ViewControllerRegistry registry) {
        registry.addViewController(SINGLE_SEGMENT_ROUTE_PATTERN).setViewName(SPA_ENTRY_POINT);
        registry.addViewController(NESTED_ROUTE_PATTERN).setViewName(SPA_ENTRY_POINT);
    }
}
