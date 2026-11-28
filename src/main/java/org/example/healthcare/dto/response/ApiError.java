package org.example.healthcare.dto.response;

import com.fasterxml.jackson.annotation.JsonInclude;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.Map;

@Data
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
@Schema(description = "Uniform error body returned for every failed request")
public class ApiError {

    @Schema(description = "When the error happened")
    private LocalDateTime timestamp;

    @Schema(description = "Numeric HTTP status", example = "404")
    private int status;

    @Schema(description = "HTTP status text", example = "Not Found")
    private String error;

    @Schema(description = "Human-readable explanation", example = "Doctor with id 42 was not found")
    private String message;

    @Schema(description = "Request path that failed", example = "/api/doctors/42")
    private String path;

    @Schema(description = "Field name -> problem. Only present for validation errors (HTTP 400)")
    private Map<String, String> validationErrors;
}
