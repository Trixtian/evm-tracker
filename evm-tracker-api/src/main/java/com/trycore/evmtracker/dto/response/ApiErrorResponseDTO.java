package com.trycore.evmtracker.dto.response;

import java.time.LocalDateTime;
import java.util.Map;

import com.fasterxml.jackson.annotation.JsonInclude;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/** Uniform error contract. Never carries stack traces or internal class names. */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
@Schema(description = "Structured error payload returned by every failing endpoint")
public class ApiErrorResponseDTO {

    @Schema(description = "Server time when the error was produced", example = "2026-08-06T14:32:10.123")
    private LocalDateTime timestamp;

    @Schema(description = "HTTP status code", example = "404")
    private Integer status;

    @Schema(description = "HTTP status reason phrase", example = "Not Found")
    private String error;

    @Schema(description = "Human-readable explanation", example = "Project 42 was not found")
    private String message;

    @Schema(description = "Requested path", example = "/api/v1/projects/42")
    private String path;

    @Schema(description = "Field-level violations, present only on validation failures",
            example = "{\"name\": \"Project name is required\"}")
    private Map<String, String> errors;
}
