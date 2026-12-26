package com.staybill.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;

public record CreateRoomRequest(
        @NotBlank(message = "Room number is required") String roomNumber,
        @NotNull(message = "Capacity is required") @Min(value = 1, message = "Capacity must be at least 1") Integer capacity,
        @NotNull(message = "Rent per bed is required") @DecimalMin(value = "1.00", message = "Rent must be positive") BigDecimal rentPerBed,
        Double lastMeterReading
) {}