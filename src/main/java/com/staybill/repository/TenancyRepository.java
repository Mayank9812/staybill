package com.staybill.repository;

import com.staybill.entity.Tenancy;
import com.staybill.entity.TenancyStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface TenancyRepository extends JpaRepository<Tenancy, Long> {
    long countByRoomIdAndStatus(Long roomId, TenancyStatus status);
    boolean existsByTenantIdAndStatus(Long tenantId, TenancyStatus status);
    List<Tenancy> findByRoomIdAndStatus(Long roomId, TenancyStatus status);
    List<Tenancy> findByRoom_Owner_Id(Long ownerId);
}