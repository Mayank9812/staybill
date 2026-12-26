package com.staybill.dto;

import java.math.BigDecimal;

public record OwnerSummaryResponse(
        long totalBills,
        BigDecimal totalBilledAmount,
        BigDecimal totalCollectedAmount,
        BigDecimal totalPendingAmount,
        long paidCount,
        long unpaidCount,
        long partialCount,
        long overdueCount
) {}
