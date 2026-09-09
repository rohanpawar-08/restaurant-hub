package com.restauranthub.config;

import java.io.IOException;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Arrays;
import java.util.List;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.io.Resource;
import org.springframework.util.StringUtils;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;
import org.springframework.web.servlet.config.annotation.CorsRegistry;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;
import org.springframework.web.servlet.resource.PathResourceResolver;

/**
 * Centralized Spring MVC Configuration for:
 * 1. Cross-Origin Resource Sharing (CORS)
 * 2. Public read-only serving of locally uploaded media assets under /media/**
 * 3. Serving Angular SPA production static resources and safe client-side route fallback to /index.html
 */
@Configuration
public class WebMvcConfig implements WebMvcConfigurer {

    private final List<String> allowedOrigins;
    private final String mediaLocalRoot;

    public WebMvcConfig(
            @Value("${app.cors.allowed-origins:http://localhost:4200}") String[] allowedOrigins,
            @Value("${app.media.local.root:${MEDIA_LOCAL_ROOT:uploads}}") String mediaLocalRoot
    ) {
        this.allowedOrigins = allowedOrigins != null
                ? Arrays.stream(allowedOrigins)
                        .map(String::trim)
                        .filter(StringUtils::hasText)
                        .toList()
                : List.of();
        this.mediaLocalRoot = mediaLocalRoot != null ? mediaLocalRoot.trim() : "uploads";
    }

    public List<String> getAllowedOrigins() {
        return allowedOrigins;
    }

    @Override
    public void addCorsMappings(CorsRegistry registry) {
        if (!allowedOrigins.isEmpty()) {
            registry.addMapping("/api/**")
                    .allowedOrigins(allowedOrigins.toArray(String[]::new))
                    .allowedMethods("GET", "POST", "PUT", "DELETE", "OPTIONS", "PATCH")
                    .allowedHeaders("*")
                    .allowCredentials(true)
                    .maxAge(3600);
        }
    }

    @Override
    public void addResourceHandlers(ResourceHandlerRegistry registry) {
        // 1. Uploaded media assets (/media/**)
        Path uploadDir = Paths.get(mediaLocalRoot).toAbsolutePath().normalize();
        String uploadPath = uploadDir.toUri().toString();
        if (!uploadPath.endsWith("/")) {
            uploadPath += "/";
        }

        registry.addResourceHandler("/media/**")
                .addResourceLocations(uploadPath)
                .setCachePeriod(3600);

        // 2. Angular SPA static assets and client-side route fallback
        registry.addResourceHandler("/**")
                .addResourceLocations("classpath:/static/")
                .resourceChain(true)
                .addResolver(new PathResourceResolver() {
                    @Override
                    protected Resource getResource(String resourcePath, Resource location) throws IOException {
                        Resource requestedResource = location.createRelative(resourcePath);
                        if (requestedResource.exists() && requestedResource.isReadable()) {
                            return requestedResource;
                        }

                        // Never forward API, media, or documentation routes to Angular SPA
                        String normalized = resourcePath.startsWith("/") ? resourcePath.substring(1) : resourcePath;
                        if (normalized.startsWith("api")
                                || normalized.startsWith("media")
                                || normalized.startsWith("v3/api-docs")
                                || normalized.startsWith("swagger-ui")
                                || normalized.contains(".")) {
                            return null;
                        }

                        // Forward unmapped client-side route to Angular index.html
                        Resource indexHtml = location.createRelative("index.html");
                        if (indexHtml.exists() && indexHtml.isReadable()) {
                            return indexHtml;
                        }

                        return null;
                    }
                });
    }

    @Bean
    public CorsConfigurationSource corsConfigurationSource() {
        CorsConfiguration configuration = new CorsConfiguration();
        if (!allowedOrigins.isEmpty()) {
            configuration.setAllowedOrigins(allowedOrigins);
            configuration.setAllowedMethods(Arrays.asList("GET", "POST", "PUT", "DELETE", "OPTIONS", "PATCH"));
            configuration.setAllowedHeaders(Arrays.asList("*"));
            configuration.setAllowCredentials(true);
            configuration.setMaxAge(3600L);
        }

        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", configuration);
        return source;
    }
}

