package com.staybill.repository;

import com.staybill.entity.Bill;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface BillRepository extends JpaRepository<Bill, Long> {
    boolean existsByTenancyIdAndBillingMonth(Long tenancyId, String billingMonth);
    List<Bill> findByTenancy_Room_Owner_IdOrderByCreatedAtDesc(Long ownerId);
    List<Bill> findByTenancy_Tenant_IdOrderByBillingMonthDesc(Long tenantId);
}