package com.staybill.service;

import com.staybill.dto.BillResponse;
import com.staybill.dto.GenerateRoomBillRequest;
import com.staybill.dto.OwnerSummaryResponse;
import com.staybill.dto.RecordPaymentRequest;
import com.staybill.entity.*;
import com.staybill.repository.BillRepository;
import com.staybill.repository.RoomRepository;
import com.staybill.repository.TenancyRepository;
import com.staybill.repository.UserRepository;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

@Service
public class BillService {

    private static final Pattern BILLING_MONTH_PATTERN = Pattern.compile("^\\d{4}-\\d{2}$");

    private final BillRepository billRepository;
    private final RoomRepository roomRepository;
    private final TenancyRepository tenancyRepository;
    private final UserRepository userRepository;

    public BillService(BillRepository billRepository,
                       RoomRepository roomRepository,
                       TenancyRepository tenancyRepository,
                       UserRepository userRepository) {
        this.billRepository = billRepository;
        this.roomRepository = roomRepository;
        this.tenancyRepository = tenancyRepository;
        this.userRepository = userRepository;
    }

    @Transactional
    public List<BillResponse> generateRoomBills(GenerateRoomBillRequest request) {
        Room room = roomRepository.findById(request.roomId())
                .orElseThrow(() -> new IllegalArgumentException("Room not found with id: " + request.roomId()));

        double previousReading = room.getLastMeterReading();
        double currentReading = request.currentMeterReading();

        if (currentReading < previousReading) {
            throw new IllegalArgumentException(
                    "Current meter reading (" + currentReading + ") cannot be less than previous reading (" + previousReading + ")"
            );
        }

        List<Tenancy> activeTenancies = tenancyRepository.findByRoomIdAndStatus(room.getId(), TenancyStatus.ACTIVE);
        if (activeTenancies.isEmpty()) {
            throw new IllegalArgumentException("No active tenants in Room " + room.getRoomNumber() + " to generate bills");
        }

        // Idempotency check: prevent duplicate billing for the same month
        for (Tenancy tenancy : activeTenancies) {
            if (billRepository.existsByTenancyIdAndBillingMonth(tenancy.getId(), request.billingMonth())) {
                throw new IllegalArgumentException(
                        "Bill already exists for " + tenancy.getTenant().getName() + " for month " + request.billingMonth()
                );
            }
        }

        // Electricity split math
        double totalUnits = currentReading - previousReading;
        int tenantCount = activeTenancies.size();
        double unitsPerTenant = Math.round((totalUnits / tenantCount) * 100.0) / 100.0;

        BigDecimal totalElecCost = BigDecimal.valueOf(totalUnits).multiply(request.ratePerUnit());
        BigDecimal elecPerTenant = totalElecCost.divide(BigDecimal.valueOf(tenantCount), 2, RoundingMode.HALF_UP);
        BigDecimal otherPerTenant = request.otherCharges() != null ? request.otherCharges() : BigDecimal.ZERO;
        BigDecimal rentPerTenant = room.getRentPerBed();
        BigDecimal totalPerTenant = rentPerTenant.add(elecPerTenant).add(otherPerTenant);

        List<Bill> billsToSave = new ArrayList<>();
        for (Tenancy tenancy : activeTenancies) {
            Bill bill = new Bill();
            bill.setTenancy(tenancy);
            bill.setBillingMonth(request.billingMonth());
            bill.setPreviousReading(previousReading);
            bill.setCurrentReading(currentReading);
            bill.setElecUnitsPerTenant(unitsPerTenant);
            bill.setRatePerUnit(request.ratePerUnit());
            bill.setRentAmount(rentPerTenant);
            bill.setElecAmount(elecPerTenant);
            bill.setOtherCharges(otherPerTenant);
            bill.setTotalAmount(totalPerTenant);
            bill.setPaidAmount(BigDecimal.ZERO);
            bill.setDueDate(request.dueDate());
            bill.setStatus(BillStatus.UNPAID);
            billsToSave.add(bill);
        }

        List<Bill> savedBills = billRepository.saveAll(billsToSave);

        // Update room's latest meter reading inside the same transaction
        room.setLastMeterReading(currentReading);
        roomRepository.save(room);

        return savedBills.stream()
                .map(BillResponse::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<BillResponse> getBillsByOwner(Long ownerId) {
        return billRepository.findByTenancy_Room_Owner_IdOrderByCreatedAtDesc(ownerId)
                .stream()
                .map(BillResponse::from)
                .toList();
    }

    @Transactional
    public BillResponse recordPayment(Long billId, RecordPaymentRequest request) {
        Bill bill = billRepository.findById(billId)
                .orElseThrow(() -> new IllegalArgumentException("Bill not found with id: " + billId));

        if (bill.getStatus() == BillStatus.PAID) {
            throw new IllegalArgumentException("Bill is already PAID");
        }

        BigDecimal pendingAmount = bill.getTotalAmount().subtract(bill.getPaidAmount());
        if (request.amount().compareTo(pendingAmount) > 0) {
            throw new IllegalArgumentException(
                    "Payment amount (" + request.amount() + ") exceeds pending amount (" + pendingAmount + ")"
            );
        }

        BigDecimal newPaidAmount = bill.getPaidAmount().add(request.amount());
        bill.setPaidAmount(newPaidAmount);

        if (newPaidAmount.compareTo(bill.getTotalAmount()) == 0) {
            bill.setStatus(BillStatus.PAID);
        } else if (bill.getDueDate().isBefore(LocalDate.now())) {
            bill.setStatus(BillStatus.OVERDUE);
        } else {
            bill.setStatus(BillStatus.PARTIAL);
        }

        Bill saved = billRepository.save(bill);
        return BillResponse.from(saved);
    }

    @Transactional
    public int markOverdueBills() {
        List<Bill> overdueBills = billRepository.findByStatusInAndDueDateBefore(
                List.of(BillStatus.UNPAID, BillStatus.PARTIAL),
                LocalDate.now()
        );
        if (overdueBills.isEmpty()) {
            return 0;
        }
        for (Bill bill : overdueBills) {
            bill.setStatus(BillStatus.OVERDUE);
        }
        billRepository.saveAll(overdueBills);
        return overdueBills.size();
    }

    @Transactional(readOnly = true)
    public OwnerSummaryResponse getOwnerSummary(Long ownerId, String billingMonth) {
        List<Bill> bills;
        if (billingMonth != null && !billingMonth.isBlank()) {
            if (!BILLING_MONTH_PATTERN.matcher(billingMonth).matches()) {
                throw new IllegalArgumentException("Billing month must be in YYYY-MM format (e.g. 2026-12)");
            }
            bills = billRepository.findByTenancy_Room_Owner_IdAndBillingMonth(ownerId, billingMonth);
        } else {
            bills = billRepository.findByTenancy_Room_Owner_IdOrderByCreatedAtDesc(ownerId);
        }

        BigDecimal totalBilled = BigDecimal.ZERO;
        BigDecimal totalCollected = BigDecimal.ZERO;
        long paidCount = 0;
        long unpaidCount = 0;
        long partialCount = 0;
        long overdueCount = 0;

        for (Bill bill : bills) {
            totalBilled = totalBilled.add(bill.getTotalAmount());
            totalCollected = totalCollected.add(bill.getPaidAmount());
            switch (bill.getStatus()) {
                case PAID -> paidCount++;
                case UNPAID -> unpaidCount++;
                case PARTIAL -> partialCount++;
                case OVERDUE -> overdueCount++;
            }
        }

        BigDecimal totalPending = totalBilled.subtract(totalCollected);
        return new OwnerSummaryResponse(
                bills.size(),
                totalBilled,
                totalCollected,
                totalPending,
                paidCount,
                unpaidCount,
                partialCount,
                overdueCount
        );
    }

    @Transactional(readOnly = true)
    public List<BillResponse> getBillsByTenant(Long tenantId) {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication != null && authentication.isAuthenticated()) {
            boolean isTenant = authentication.getAuthorities().stream()
                    .anyMatch(a -> "ROLE_TENANT".equals(a.getAuthority()));
            if (isTenant) {
                User currentUser = userRepository.findByEmail(authentication.getName())
                        .orElseThrow(() -> new AccessDeniedException("Authenticated user not found"));
                if (!currentUser.getId().equals(tenantId)) {
                    throw new AccessDeniedException("Tenants can only view their own bills");
                }
            }
        }

        return billRepository.findByTenancy_Tenant_IdOrderByBillingMonthDesc(tenantId)
                .stream()
                .map(BillResponse::from)
                .toList();
    }
}