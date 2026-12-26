package com.staybill.controller;

import com.staybill.dto.AssignTenantRequest;
import com.staybill.dto.TenancyResponse;
import com.staybill.service.TenancyService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import java.util.List;

@RestController
@RequestMapping("/api/tenancies")
public class TenancyController {

    private final TenancyService tenancyService;

    public TenancyController(TenancyService tenancyService) {
        this.tenancyService = tenancyService;
    }

    @PostMapping
    public ResponseEntity<TenancyResponse> assignTenant(@Valid @RequestBody AssignTenantRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(tenancyService.assignTenant(request));
    }

    @PatchMapping("/{tenancyId}/vacate")
    public ResponseEntity<TenancyResponse> vacateTenant(@PathVariable Long tenancyId) {
        return ResponseEntity.ok(tenancyService.vacateTenant(tenancyId));
    }

    @GetMapping("/room/{roomId}/active")
    public ResponseEntity<List<TenancyResponse>> getActiveTenanciesByRoom(@PathVariable Long roomId) {
        return ResponseEntity.ok(tenancyService.getActiveTenanciesByRoom(roomId));
    }

    @GetMapping("/owner/{ownerId}")
    public ResponseEntity<List<TenancyResponse>> getTenanciesByOwner(@PathVariable Long ownerId) {
        return ResponseEntity.ok(tenancyService.getTenanciesByOwner(ownerId));
    }
}