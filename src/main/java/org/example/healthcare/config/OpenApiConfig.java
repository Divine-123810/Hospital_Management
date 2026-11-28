package org.example.healthcare.config;

import io.swagger.v3.core.converter.ModelConverters;
import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Contact;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.media.Content;
import io.swagger.v3.oas.models.media.MediaType;
import io.swagger.v3.oas.models.media.Schema;
import io.swagger.v3.oas.models.responses.ApiResponse;
import io.swagger.v3.oas.models.responses.ApiResponses;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.example.healthcare.dto.response.ApiError;
import org.springdoc.core.customizers.OperationCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.Map;
import java.util.TreeMap;

@Configuration
public class OpenApiConfig {

    public static final String BEARER_AUTH = "bearerAuth";

    private static final Map<String, String> STANDARD_ERRORS = Map.of(
            "400", "Bad Request - the JSON is malformed, a field failed validation (each field is listed in "
                    + "validationErrors) or a parameter has an invalid value",
            "401", "Unauthorized - no token was sent, or the token is invalid, expired or logged out, "
                    + "or the account is deactivated or locked",
            "403", "Forbidden - you are logged in, but your role or your relationship to this record does not allow this",
            "500", "Internal Server Error - something unexpected went wrong; the details are in the server log");

    @Bean
    public OpenAPI hospitalOpenApi() {
        Components components = new Components()
                .addSecuritySchemes(BEARER_AUTH, new SecurityScheme()
                        .type(SecurityScheme.Type.HTTP)
                        .scheme("bearer")
                        .bearerFormat("JWT")
                        .description("Paste the accessToken from /api/auth/login, /api/auth/register or Google login"));
        ModelConverters.getInstance().read(ApiError.class).forEach(components::addSchemas);
        return new OpenAPI()
                .components(components)
                .addSecurityItem(new SecurityRequirement().addList(BEARER_AUTH))
                .info(new Info()
                        .title("Hospital Management System")
                        .version("1.0")
                        .contact(new Contact().name("Hospital Management System"))
                        .description("""
                                REST API for patients, doctors, departments, appointments and medical records.

                                Log in with **POST /api/auth/login** (or open `/oauth2/authorization/google` in a browser),
                                then click **Authorize** and paste the `accessToken`.
                                Every endpoint below lists who may call it and every status code it can return.
                                """));
    }

    /**
     * Adds the error answers every endpoint can give (400, 401, 403, 500) to each operation, next to the
     * endpoint-specific ones declared on the controller methods. Public endpoints get no 401/403.
     */
    @Bean
    public OperationCustomizer standardErrorResponses() {
        return (operation, handlerMethod) -> {
            ApiResponses responses = operation.getResponses() == null ? new ApiResponses() : operation.getResponses();
            boolean secured = operation.getSecurity() == null || !operation.getSecurity().isEmpty();
            STANDARD_ERRORS.forEach((code, description) -> {
                boolean authError = code.equals("401") || code.equals("403");
                if ((secured || !authError) && !responses.containsKey(code)) {
                    responses.addApiResponse(code, errorResponse(description));
                }
            });
            ApiResponses sorted = new ApiResponses();
            new TreeMap<>(responses).forEach(sorted::addApiResponse);
            operation.setResponses(sorted);
            return operation;
        };
    }

    private static ApiResponse errorResponse(String description) {
        Schema<?> apiError = new Schema<>().$ref("#/components/schemas/ApiError");
        return new ApiResponse()
                .description(description)
                .content(new Content().addMediaType("application/json", new MediaType().schema(apiError)));
    }
}
