package com.trycore.evmtracker.config;

import java.io.IOException;

import org.springframework.boot.autoconfigure.web.WebProperties;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.io.Resource;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;
import org.springframework.web.servlet.resource.PathResourceResolver;

import lombok.RequiredArgsConstructor;

/**
 * Serves the Angular bundle and falls back to its entry point for client-side routes,
 * so refreshing the browser on /projects/1 does not return 404 in the single-container deployment.
 *
 * A resource resolver is used instead of view controllers because PathPattern, the default
 * path matcher since Spring Boot 3, only accepts "**" as the last element of a pattern.
 */
@Configuration
@RequiredArgsConstructor
public class WebRoutingConfiguration implements WebMvcConfigurer {

    private static final String ANY_PATH_PATTERN = "/**";
    private static final String SPA_ENTRY_POINT = "index.html";
    private static final char EXTENSION_SEPARATOR = '.';

    private final WebProperties webProperties;

    @Override
    public void addResourceHandlers(ResourceHandlerRegistry registry) {
        registry.addResourceHandler(ANY_PATH_PATTERN)
                .addResourceLocations(webProperties.getResources().getStaticLocations())
                .resourceChain(true)
                .addResolver(new SpaEntryPointResolver());
    }

    /**
     * REST endpoints are unaffected: controller mappings are matched before any resource handler,
     * so /api/**, /v3/api-docs and /swagger-ui never reach this resolver.
     */
    private static final class SpaEntryPointResolver extends PathResourceResolver {

        @Override
        protected Resource getResource(String resourcePath, Resource location) throws IOException {
            // super performs the "is the resource under this location" check, so traversal stays blocked.
            Resource requestedResource = super.getResource(resourcePath, location);
            if (requestedResource != null) {
                return requestedResource;
            }

            // A missing file with an extension stays a 404; serving index.html would hide broken assets.
            if (resourcePath.indexOf(EXTENSION_SEPARATOR) >= 0) {
                return null;
            }

            return super.getResource(SPA_ENTRY_POINT, location);
        }
    }
}
