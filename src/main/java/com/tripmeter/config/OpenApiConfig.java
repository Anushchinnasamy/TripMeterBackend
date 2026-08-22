package com.tripmeter.config;

import io.swagger.v3.oas.annotations.OpenAPIDefinition;
import io.swagger.v3.oas.annotations.enums.SecuritySchemeIn;
import io.swagger.v3.oas.annotations.enums.SecuritySchemeType;
import io.swagger.v3.oas.annotations.info.Info;
import io.swagger.v3.oas.annotations.security.SecurityScheme;
import org.springframework.context.annotation.Configuration;

/**
 * Global Swagger UI metadata and the {@code bearerAuth} scheme every
 * authenticated endpoint references via {@code @SecurityRequirement} - this
 * is what makes the "Authorize" button in swagger-ui actually work, letting
 * a reviewer paste an access token once and try every endpoint from the UI
 * rather than hand-crafting curl commands.
 */
@Configuration
@OpenAPIDefinition(
        info = @Info(
                title = "Trip Meter API",
                version = "v1",
                description = "Earnings-truth API for Indian gig-economy riders. Riders log raw shifts, "
                        + "fill-ups/charges, and expenses; this API derives mileage, net earnings, "
                        + "cost-per-km, and month-on-month growth from those entries - nothing is scraped "
                        + "from platform apps. See the project README for the full architecture and the "
                        + "algorithms behind each derived figure."))
@SecurityScheme(
        name = "bearerAuth",
        type = SecuritySchemeType.HTTP,
        scheme = "bearer",
        bearerFormat = "JWT",
        in = SecuritySchemeIn.HEADER,
        description = "Access token from POST /api/v1/auth/login or /register")
@SecurityScheme(
        name = "jobToken",
        type = SecuritySchemeType.APIKEY,
        paramName = "X-Job-Token",
        in = SecuritySchemeIn.HEADER,
        description = "Shared secret for the external free-tier job pinger - not a rider credential")
public class OpenApiConfig {
}
