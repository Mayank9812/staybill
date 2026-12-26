package com.staybill.dto;

import com.staybill.entity.Bill;
import com.staybill.entity.BillStatus;
import java.math.BigDecimal;
import java.time.LocalDate;

public record BillResponse(
        Long id,
        Long tenancyId,
        Long roomId,
        String roomNumber,
        Long tenantId,
        String tenantName,
        String billingMonth,
        Double previousReading,
        Double currentReading,
        Double elecUnitsPerTenant,
        BigDecimal ratePerUnit,
        BigDecimal rentAmount,
        BigDecimal elecAmount,
        BigDecimal otherCharges,
        BigDecimal totalAmount,
        BigDecimal paidAmount,
        BigDecimal pendingAmount,
        LocalDate dueDate,
        BillStatus status
) {
    public static BillResponse from(Bill bill) {
        return new BillResponse(
                bill.getId(),
                bill.getTenancy().getId(),
                bill.getTenancy().getRoom().getId(),
                bill.getTenancy().getRoom().getRoomNumber(),
                bill.getTenancy().getTenant().getId(),
                bill.getTenancy().getTenant().getName(),
                bill.getBillingMonth(),
                bill.getPreviousReading(),
                bill.getCurrentReading(),
                bill.getElecUnitsPerTenant(),
                bill.getRatePerUnit(),
                bill.getRentAmount(),
                bill.getElecAmount(),
                bill.getOtherCharges(),
                bill.getTotalAmount(),
                bill.getPaidAmount(),
                bill.getTotalAmount().subtract(bill.getPaidAmount()),
                bill.getDueDate(),
                bill.getStatus()
        );
    }
}