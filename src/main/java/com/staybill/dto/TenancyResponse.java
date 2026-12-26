package com.staybill.dto;

import com.staybill.entity.Tenancy;
import com.staybill.entity.TenancyStatus;
import java.math.BigDecimal;
import java.time.LocalDate;

public record TenancyResponse(
        Long id,
        Long roomId,
        String roomNumber,
        Long tenantId,
        String tenantName,
        LocalDate moveInDate,
        LocalDate moveOutDate,
        BigDecimal depositAmount,
        TenancyStatus status
) {
    public static TenancyResponse from(Tenancy tenancy) {
        return new TenancyResponse(
                tenancy.getId(),
                tenancy.getRoom().getId(),
                tenancy.getRoom().getRoomNumber(),
                tenancy.getTenant().getId(),
                tenancy.getTenant().getName(),
                tenancy.getMoveInDate(),
                tenancy.getMoveOutDate(),
                tenancy.getDepositAmount(),
                tenancy.getStatus()
        );
    }
}