package com.manohar.aitripwarroom.trip.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDate;

public record CreateTripRequest(
        @NotBlank
        @Size(max = 120)
        String destination,

        @NotNull
        LocalDate startDate,

        @NotNull
        LocalDate endDate,

        @NotNull
        @DecimalMin("0.01")
        @Digits(integer = 10, fraction = 2)
        BigDecimal totalBudget,

        @Pattern(regexp = "[A-Za-z]{3}", message = "currencyCode must be a 3-letter ISO currency code")
        String currencyCode,

        @NotNull
        @Min(2)
        @Max(100)
        Integer maxParticipants
) {
}
