package com.trycore.evmtracker.dto.request;

import java.math.BigDecimal;

import com.trycore.evmtracker.common.DomainConstants;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * The owning project is taken from the request path (/api/projects/{projectId}/activities),
 * so it is deliberately absent from the body to avoid two conflicting sources of truth.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "Payload to create or update an activity with its EVM inputs")
public class ActivityRequestDTO {

    @NotBlank(message = "Activity name is required")
    @Size(max = DomainConstants.ACTIVITY_NAME_MAX_LENGTH,
            message = "Activity name must not exceed {max} characters")
    @Schema(example = "Data migration scripts")
    private String name;

    @NotNull(message = "Budget at completion is required")
    @DecimalMin(value = DomainConstants.MINIMUM_MONETARY_AMOUNT,
            message = "Budget at completion must not be negative")
    @Digits(integer = DomainConstants.MONETARY_PRECISION - DomainConstants.MONETARY_SCALE,
            fraction = DomainConstants.MONETARY_SCALE)
    @Schema(description = "BAC: total planned budget for the activity", example = "120000.00")
    private BigDecimal budgetAtCompletion;

    @NotNull(message = "Planned progress percentage is required")
    @DecimalMin(value = DomainConstants.MINIMUM_PERCENTAGE,
            message = "Planned progress percentage must not be below {value}")
    @DecimalMax(value = DomainConstants.MAXIMUM_PERCENTAGE,
            message = "Planned progress percentage must not exceed {value}")
    @Digits(integer = DomainConstants.PERCENTAGE_PRECISION - DomainConstants.PERCENTAGE_SCALE,
            fraction = DomainConstants.PERCENTAGE_SCALE)
    @Schema(description = "Planned completion from 0 to 100, drives Planned Value", example = "40.00")
    private BigDecimal plannedProgressPercentage;

    @NotNull(message = "Actual progress percentage is required")
    @DecimalMin(value = DomainConstants.MINIMUM_PERCENTAGE,
            message = "Actual progress percentage must not be below {value}")
    @DecimalMax(value = DomainConstants.MAXIMUM_PERCENTAGE,
            message = "Actual progress percentage must not exceed {value}")
    @Digits(integer = DomainConstants.PERCENTAGE_PRECISION - DomainConstants.PERCENTAGE_SCALE,
            fraction = DomainConstants.PERCENTAGE_SCALE)
    @Schema(description = "Real completion from 0 to 100, drives Earned Value", example = "35.00")
    private BigDecimal actualProgressPercentage;

    @NotNull(message = "Actual cost is required")
    @DecimalMin(value = DomainConstants.MINIMUM_MONETARY_AMOUNT,
            message = "Actual cost must not be negative")
    @Digits(integer = DomainConstants.MONETARY_PRECISION - DomainConstants.MONETARY_SCALE,
            fraction = DomainConstants.MONETARY_SCALE)
    @Schema(description = "AC: cost incurred to date", example = "48500.00")
    private BigDecimal actualCost;

    @Schema(description = "Optional owner of the work. Null clears any previous assignment. "
            + "Assigning a user does not grant them access to the project.", example = "2")
    private Long assignedUserId;
}
