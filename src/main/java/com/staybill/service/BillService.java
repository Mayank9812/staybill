package com.staybill.service;

import com.staybill.dto.BillResponse;
import com.staybill.dto.GenerateRoomBillRequest;
import com.staybill.entity.*;
import com.staybill.repository.BillRepository;
import com.staybill.repository.RoomRepository;
import com.staybill.repository.TenancyRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;

@Service
public class BillService {

    private final BillRepository billRepository;
    private final RoomRepository roomRepository;
    private final TenancyRepository tenancyRepository;

    public BillService(BillRepository billRepository,
                       RoomRepository roomRepository,
                       TenancyRepository tenancyRepository) {
        this.billRepository = billRepository;
        this.roomRepository = roomRepository;
        this.tenancyRepository = tenancyRepository;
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

    @Transactional(readOnly = true)
    public List<BillResponse> getBillsByTenant(Long tenantId) {
        return billRepository.findByTenancy_Tenant_IdOrderByBillingMonthDesc(tenantId)
                .stream()
                .map(BillResponse::from)
                .toList();
    }
}