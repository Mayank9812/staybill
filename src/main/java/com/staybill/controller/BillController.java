package com.staybill.controller;

import com.staybill.dto.BillResponse;
import com.staybill.dto.GenerateRoomBillRequest;
import com.staybill.dto.OwnerSummaryResponse;
import com.staybill.dto.RecordPaymentRequest;
import com.staybill.service.BillService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import java.util.List;

@RestController
@RequestMapping("/api/bills")
public class BillController {

    private final BillService billService;

    public BillController(BillService billService) {
        this.billService = billService;
    }

    @PostMapping("/generate")
    public ResponseEntity<List<BillResponse>> generateRoomBills(@Valid @RequestBody GenerateRoomBillRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(billService.generateRoomBills(request));
    }

    @GetMapping("/owner/{ownerId}")
    public ResponseEntity<List<BillResponse>> getBillsByOwner(@PathVariable Long ownerId) {
        return ResponseEntity.ok(billService.getBillsByOwner(ownerId));
    }

    @GetMapping("/owner/{ownerId}/summary")
    public ResponseEntity<OwnerSummaryResponse> getOwnerSummary(
            @PathVariable Long ownerId,
            @RequestParam(required = false) String billingMonth) {
        return ResponseEntity.ok(billService.getOwnerSummary(ownerId, billingMonth));
    }

    @PatchMapping("/{billId}/pay")
    public ResponseEntity<BillResponse> recordPayment(
            @PathVariable Long billId,
            @Valid @RequestBody RecordPaymentRequest request) {
        return ResponseEntity.ok(billService.recordPayment(billId, request));
    }

    @GetMapping("/tenant/{tenantId}")
    public ResponseEntity<List<BillResponse>> getBillsByTenant(@PathVariable Long tenantId) {
        return ResponseEntity.ok(billService.getBillsByTenant(tenantId));
    }
}