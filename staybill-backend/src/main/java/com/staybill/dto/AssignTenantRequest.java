package com.staybill.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;
import java.time.LocalDate;

public record AssignTenantRequest(
        @NotNull(message = "Room ID is required") Long roomId,
        @NotNull(message = "Tenant ID is required") Long tenantId,
        @NotNull(message = "Move-in date is required") LocalDate moveInDate,
        @NotNull(message = "Deposit amount is required")
        @DecimalMin(value = "0.00", message = "Deposit cannot be negative") BigDecimal depositAmount
) {}