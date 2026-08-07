package com.trycore.evmtracker.dto.response;

import java.math.BigDecimal;

import com.trycore.evmtracker.domain.CostPerformanceStatus;
import com.trycore.evmtracker.domain.SchedulePerformanceStatus;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Earned Value indicators. A null index or estimate means the underlying division
 * was undefined; consumers should render it as "not applicable", never as zero.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "Earned Value Management indicators")
public class EvmMetricsDTO {

    @Schema(description = "BAC: budget at completion", example = "100000.00")
    private BigDecimal budgetAtCompletion;

    @Schema(description = "AC: actual cost incurred to date", example = "45000.00")
    private BigDecimal actualCost;

    @Schema(description = "PV: planned value, (plannedProgress / 100) * BAC", example = "50000.00")
    private BigDecimal plannedValue;

    @Schema(description = "EV: earned value, (actualProgress / 100) * BAC", example = "40000.00")
    private BigDecimal earnedValue;

    @Schema(description = "CV: cost variance, EV - AC. Negative means overspending", example = "-5000.00")
    private BigDecimal costVariance;

    @Schema(description = "SV: schedule variance, EV - PV. Negative means delay", example = "-10000.00")
    private BigDecimal scheduleVariance;

    @Schema(description = "CPI: cost performance index, EV / AC. Null when AC is zero and EV is positive",
            example = "0.89")
    private BigDecimal costPerformanceIndex;

    @Schema(description = "SPI: schedule performance index, EV / PV. Null when PV is zero and EV is positive",
            example = "0.80")
    private BigDecimal schedulePerformanceIndex;

    @Schema(description = "EAC: estimate at completion, BAC / CPI. Null when CPI is zero or undefined",
            example = "112359.55")
    private BigDecimal estimateAtCompletion;

    @Schema(description = "VAC: variance at completion, BAC - EAC. Null when EAC is undefined",
            example = "-12359.55")
    private BigDecimal varianceAtCompletion;

    @Schema(description = "Machine-readable cost reading, derived from CPI")
    private CostPerformanceStatus costPerformanceStatus;

    @Schema(description = "Human-readable cost reading", example = "Sobre presupuesto")
    private String costPerformanceStatusLabel;

    @Schema(description = "Machine-readable schedule reading, derived from SPI")
    private SchedulePerformanceStatus schedulePerformanceStatus;

    @Schema(description = "Human-readable schedule reading", example = "Atrasado")
    private String schedulePerformanceStatusLabel;
}
