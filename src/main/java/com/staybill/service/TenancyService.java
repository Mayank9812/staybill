package com.staybill.service;

import com.staybill.dto.AssignTenantRequest;
import com.staybill.dto.TenancyResponse;
import com.staybill.entity.Role;
import com.staybill.entity.Room;
import com.staybill.entity.Tenancy;
import com.staybill.entity.TenancyStatus;
import com.staybill.entity.User;
import com.staybill.repository.RoomRepository;
import com.staybill.repository.TenancyRepository;
import com.staybill.repository.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.LocalDate;
import java.util.List;

@Service
public class TenancyService {

    private final TenancyRepository tenancyRepository;
    private final RoomRepository roomRepository;
    private final UserRepository userRepository;

    public TenancyService(TenancyRepository tenancyRepository,
                          RoomRepository roomRepository,
                          UserRepository userRepository) {
        this.tenancyRepository = tenancyRepository;
        this.roomRepository = roomRepository;
        this.userRepository = userRepository;
    }

    @Transactional
    public TenancyResponse assignTenant(AssignTenantRequest request) {
        Room room = roomRepository.findById(request.roomId())
                .orElseThrow(() -> new IllegalArgumentException("Room not found with id: " + request.roomId()));

        User tenant = userRepository.findById(request.tenantId())
                .orElseThrow(() -> new IllegalArgumentException("Tenant not found with id: " + request.tenantId()));

        if (tenant.getRole() != Role.TENANT) {
            throw new IllegalArgumentException("Only users with TENANT role can be assigned to a room");
        }

        if (tenancyRepository.existsByTenantIdAndStatus(tenant.getId(), TenancyStatus.ACTIVE)) {
            throw new IllegalArgumentException("Tenant already has an active room allocation");
        }

        long activeCount = tenancyRepository.countByRoomIdAndStatus(room.getId(), TenancyStatus.ACTIVE);
        if (activeCount >= room.getCapacity()) {
            throw new IllegalArgumentException("Room " + room.getRoomNumber() + " is already full");
        }

        Tenancy tenancy = new Tenancy();
        tenancy.setRoom(room);
        tenancy.setTenant(tenant);
        tenancy.setMoveInDate(request.moveInDate());
        tenancy.setDepositAmount(request.depositAmount());
        tenancy.setStatus(TenancyStatus.ACTIVE);

        Tenancy saved = tenancyRepository.save(tenancy);
        return TenancyResponse.from(saved);
    }

    @Transactional
    public TenancyResponse vacateTenant(Long tenancyId) {
        Tenancy tenancy = tenancyRepository.findById(tenancyId)
                .orElseThrow(() -> new IllegalArgumentException("Tenancy not found with id: " + tenancyId));

        if (tenancy.getStatus() == TenancyStatus.VACATED) {
            throw new IllegalArgumentException("Tenancy is already marked as VACATED");
        }

        tenancy.setStatus(TenancyStatus.VACATED);
        tenancy.setMoveOutDate(LocalDate.now());

        Tenancy saved = tenancyRepository.save(tenancy);
        return TenancyResponse.from(saved);
    }

    @Transactional(readOnly = true)
    public List<TenancyResponse> getActiveTenanciesByRoom(Long roomId) {
        if (!roomRepository.existsById(roomId)) {
            throw new IllegalArgumentException("Room not found with id: " + roomId);
        }
        return tenancyRepository.findByRoomIdAndStatus(roomId, TenancyStatus.ACTIVE)
                .stream()
                .map(TenancyResponse::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<TenancyResponse> getTenanciesByOwner(Long ownerId) {
        return tenancyRepository.findByRoom_Owner_Id(ownerId)
                .stream()
                .map(TenancyResponse::from)
                .toList();
    }
}