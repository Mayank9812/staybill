package com.staybill.dto;

import jakarta.validation.constraints.*;
import java.math.BigDecimal;
import java.time.LocalDate;

public record GenerateRoomBillRequest(
        @NotNull(message = "Room ID is required") Long roomId,

        @NotBlank(message = "Billing month is required")
        @Pattern(regexp = "^\\d{4}-\\d{2}$", message = "Billing month must be in YYYY-MM format (e.g. 2026-12)")
        String billingMonth,

        @NotNull(message = "Current meter reading is required")
        @PositiveOrZero(message = "Meter reading cannot be negative")
        Double currentMeterReading,

        @NotNull(message = "Rate per unit is required")
        @DecimalMin(value = "0.00", message = "Rate per unit cannot be negative")
        BigDecimal ratePerUnit,

        @DecimalMin(value = "0.00", message = "Other charges cannot be negative")
        BigDecimal otherCharges,

        @NotNull(message = "Due date is required") LocalDate dueDate
) {}