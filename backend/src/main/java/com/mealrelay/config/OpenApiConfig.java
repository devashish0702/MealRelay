package com.mealrelay.config;

import io.swagger.v3.oas.annotations.OpenAPIDefinition;
import io.swagger.v3.oas.annotations.enums.SecuritySchemeType;
import io.swagger.v3.oas.annotations.info.Contact;
import io.swagger.v3.oas.annotations.info.Info;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.security.SecurityScheme;
import org.springframework.context.annotation.Configuration;

/**
 * Configures Springdoc OpenAPI / Swagger UI metadata and Bearer JWT authentication schema.
 */
@Configuration
@OpenAPIDefinition(
        info = @Info(
                title = "MealRelay API",
                version = "v1",
                description = "Food Surplus Rescue and Donation Platform REST API",
                contact = @Contact(name = "MealRelay Engineering")
        ),
        security = @SecurityRequirement(name = "bearerAuth")
)
@SecurityScheme(
        name = "bearerAuth",
        type = SecuritySchemeType.HTTP,
        scheme = "bearer",
        bearerFormat = "JWT"
)
public class OpenApiConfig {
}
