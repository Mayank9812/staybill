package com.staybill.service;

import com.staybill.dto.BillResponse;
import com.staybill.dto.GenerateRoomBillRequest;
import com.staybill.dto.OwnerSummaryResponse;
import com.staybill.dto.RecordPaymentRequest;
import com.staybill.entity.Bill;
import com.staybill.entity.BillStatus;
import com.staybill.entity.Role;
import com.staybill.entity.Room;
import com.staybill.entity.Tenancy;
import com.staybill.entity.TenancyStatus;
import com.staybill.entity.User;
import com.staybill.repository.BillRepository;
import com.staybill.repository.RoomRepository;
import com.staybill.repository.TenancyRepository;
import com.staybill.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class BillServiceTest {

    @Mock
    private BillRepository billRepository;

    @Mock
    private RoomRepository roomRepository;

    @Mock
    private TenancyRepository tenancyRepository;

    @Mock
    private UserRepository userRepository;

    @InjectMocks
    private BillService billService;

    private Room createRoom(Long id, String roomNumber, BigDecimal rentPerBed, double lastMeterReading) {
        User owner = new User();
        owner.setId(1L);
        owner.setName("Owner");
        owner.setRole(Role.OWNER);

        Room room = new Room();
        room.setId(id);
        room.setOwner(owner);
        room.setRoomNumber(roomNumber);
        room.setCapacity(2);
        room.setRentPerBed(rentPerBed);
        room.setLastMeterReading(lastMeterReading);
        return room;
    }

    private Tenancy createTenancy(Long id, Room room, Long tenantId, String tenantName) {
        User tenant = new User();
        tenant.setId(tenantId);
        tenant.setName(tenantName);
        tenant.setRole(Role.TENANT);

        Tenancy tenancy = new Tenancy();
        tenancy.setId(id);
        tenancy.setRoom(room);
        tenancy.setTenant(tenant);
        tenancy.setStatus(TenancyStatus.ACTIVE);
        return tenancy;
    }

    private Bill createBill(Long id, Tenancy tenancy, BigDecimal totalAmount, BigDecimal paidAmount,
                            LocalDate dueDate, BillStatus status, String billingMonth) {
        Bill bill = new Bill();
        bill.setId(id);
        bill.setTenancy(tenancy);
        bill.setBillingMonth(billingMonth);
        bill.setPreviousReading(100.0);
        bill.setCurrentReading(200.0);
        bill.setElecUnitsPerTenant(50.0);
        bill.setRatePerUnit(new BigDecimal("8.00"));
        bill.setRentAmount(new BigDecimal("8000.00"));
        bill.setElecAmount(new BigDecimal("400.00"));
        bill.setOtherCharges(BigDecimal.ZERO);
        bill.setTotalAmount(totalAmount);
        bill.setPaidAmount(paidAmount);
        bill.setDueDate(dueDate);
        bill.setStatus(status);
        return bill;
    }

    @Test
    void generateRoomBills_splitsElectricityAccuratelyAndUpdatesMeterReading() {
        Room room = createRoom(1L, "101", new BigDecimal("8000.00"), 100.0);
        Tenancy t1 = createTenancy(10L, room, 2L, "Amit");
        Tenancy t2 = createTenancy(11L, room, 3L, "Rohit");

        GenerateRoomBillRequest request = new GenerateRoomBillRequest(
                1L,
                "2026-12",
                201.0,
                new BigDecimal("8.00"),
                new BigDecimal("100.00"),
                LocalDate.now().plusDays(10)
        );

        when(roomRepository.findById(1L)).thenReturn(Optional.of(room));
        when(tenancyRepository.findByRoomIdAndStatus(1L, TenancyStatus.ACTIVE)).thenReturn(List.of(t1, t2));
        when(billRepository.existsByTenancyIdAndBillingMonth(10L, "2026-12")).thenReturn(false);
        when(billRepository.existsByTenancyIdAndBillingMonth(11L, "2026-12")).thenReturn(false);
        when(billRepository.saveAll(anyList())).thenAnswer(inv -> inv.getArgument(0));
        when(roomRepository.save(any(Room.class))).thenAnswer(inv -> inv.getArgument(0));

        List<BillResponse> responses = billService.generateRoomBills(request);

        assertEquals(2, responses.size());
        for (BillResponse response : responses) {
            assertEquals(100.0, response.previousReading());
            assertEquals(201.0, response.currentReading());
            assertEquals(50.5, response.elecUnitsPerTenant());
            assertEquals(0, new BigDecimal("404.00").compareTo(response.elecAmount()));
            assertEquals(0, new BigDecimal("100.00").compareTo(response.otherCharges()));
            assertEquals(0, new BigDecimal("8504.00").compareTo(response.totalAmount()));
            assertEquals(0, BigDecimal.ZERO.compareTo(response.paidAmount()));
            assertEquals(BillStatus.UNPAID, response.status());
        }

        ArgumentCaptor<Room> roomCaptor = ArgumentCaptor.forClass(Room.class);
        verify(roomRepository).save(roomCaptor.capture());
        assertEquals(201.0, roomCaptor.getValue().getLastMeterReading());
    }

    @Test
    void generateRoomBills_rejectsCurrentReadingLessThanPrevious() {
        Room room = createRoom(1L, "101", new BigDecimal("8000.00"), 500.0);
        GenerateRoomBillRequest request = new GenerateRoomBillRequest(
                1L,
                "2026-12",
                450.0,
                new BigDecimal("8.00"),
                BigDecimal.ZERO,
                LocalDate.now().plusDays(10)
        );

        when(roomRepository.findById(1L)).thenReturn(Optional.of(room));

        IllegalArgumentException ex = assertThrows(
                IllegalArgumentException.class,
                () -> billService.generateRoomBills(request)
        );

        assertTrue(ex.getMessage().contains("cannot be less than previous reading"));
        verify(billRepository, never()).saveAll(anyList());
        verify(roomRepository, never()).save(any(Room.class));
    }

    @Test
    void generateRoomBills_rejectsDuplicateBillForSameMonth() {
        Room room = createRoom(1L, "101", new BigDecimal("8000.00"), 100.0);
        Tenancy t1 = createTenancy(10L, room, 2L, "Amit");
        GenerateRoomBillRequest request = new GenerateRoomBillRequest(
                1L,
                "2026-12",
                150.0,
                new BigDecimal("8.00"),
                BigDecimal.ZERO,
                LocalDate.now().plusDays(10)
        );

        when(roomRepository.findById(1L)).thenReturn(Optional.of(room));
        when(tenancyRepository.findByRoomIdAndStatus(1L, TenancyStatus.ACTIVE)).thenReturn(List.of(t1));
        when(billRepository.existsByTenancyIdAndBillingMonth(10L, "2026-12")).thenReturn(true);

        IllegalArgumentException ex = assertThrows(
                IllegalArgumentException.class,
                () -> billService.generateRoomBills(request)
        );

        assertTrue(ex.getMessage().contains("Bill already exists"));
        verify(billRepository, never()).saveAll(anyList());
        verify(roomRepository, never()).save(any(Room.class));
    }

    @Test
    void recordPayment_partialPaymentSetsStatusPartial() {
        Room room = createRoom(1L, "101", new BigDecimal("8000.00"), 100.0);
        Tenancy tenancy = createTenancy(10L, room, 2L, "Amit");
        Bill bill = createBill(1L, tenancy, new BigDecimal("5000.00"), BigDecimal.ZERO,
                LocalDate.now().plusDays(5), BillStatus.UNPAID, "2026-12");

        when(billRepository.findById(1L)).thenReturn(Optional.of(bill));
        when(billRepository.save(any(Bill.class))).thenAnswer(inv -> inv.getArgument(0));

        BillResponse response = billService.recordPayment(1L, new RecordPaymentRequest(new BigDecimal("2000.00")));

        assertEquals(BillStatus.PARTIAL, response.status());
        assertEquals(0, new BigDecimal("2000.00").compareTo(response.paidAmount()));
        assertEquals(0, new BigDecimal("3000.00").compareTo(response.pendingAmount()));
    }

    @Test
    void recordPayment_fullPaymentWithDifferentScaleSetsStatusPaid() {
        Room room = createRoom(1L, "101", new BigDecimal("8000.00"), 100.0);
        Tenancy tenancy = createTenancy(10L, room, 2L, "Amit");
        Bill bill = createBill(1L, tenancy, new BigDecimal("5000.00"), new BigDecimal("2000.00"),
                LocalDate.now().plusDays(5), BillStatus.PARTIAL, "2026-12");

        when(billRepository.findById(1L)).thenReturn(Optional.of(bill));
        when(billRepository.save(any(Bill.class))).thenAnswer(inv -> inv.getArgument(0));

        BillResponse response = billService.recordPayment(1L, new RecordPaymentRequest(new BigDecimal("3000")));

        assertEquals(BillStatus.PAID, response.status());
        assertEquals(0, new BigDecimal("5000.00").compareTo(response.paidAmount()));
        assertEquals(0, BigDecimal.ZERO.compareTo(response.pendingAmount()));
    }

    @Test
    void recordPayment_rejectsOverpayment() {
        Room room = createRoom(1L, "101", new BigDecimal("8000.00"), 100.0);
        Tenancy tenancy = createTenancy(10L, room, 2L, "Amit");
        Bill bill = createBill(1L, tenancy, new BigDecimal("5000.00"), new BigDecimal("2000.00"),
                LocalDate.now().plusDays(5), BillStatus.PARTIAL, "2026-12");

        when(billRepository.findById(1L)).thenReturn(Optional.of(bill));

        IllegalArgumentException ex = assertThrows(
                IllegalArgumentException.class,
                () -> billService.recordPayment(1L, new RecordPaymentRequest(new BigDecimal("3500.00")))
        );

        assertTrue(ex.getMessage().contains("exceeds pending amount"));
        verify(billRepository, never()).save(any(Bill.class));
    }

    @Test
    void recordPayment_rejectsAlreadyPaidBill() {
        Room room = createRoom(1L, "101", new BigDecimal("8000.00"), 100.0);
        Tenancy tenancy = createTenancy(10L, room, 2L, "Amit");
        Bill bill = createBill(1L, tenancy, new BigDecimal("5000.00"), new BigDecimal("5000.00"),
                LocalDate.now().plusDays(5), BillStatus.PAID, "2026-12");

        when(billRepository.findById(1L)).thenReturn(Optional.of(bill));

        IllegalArgumentException ex = assertThrows(
                IllegalArgumentException.class,
                () -> billService.recordPayment(1L, new RecordPaymentRequest(new BigDecimal("100.00")))
        );

        assertTrue(ex.getMessage().contains("already PAID"));
        verify(billRepository, never()).save(any(Bill.class));
    }

    @Test
    void recordPayment_partialPaymentOnOverdueBillKeepsStatusOverdue() {
        Room room = createRoom(1L, "101", new BigDecimal("8000.00"), 100.0);
        Tenancy tenancy = createTenancy(10L, room, 2L, "Amit");
        Bill bill = createBill(1L, tenancy, new BigDecimal("5000.00"), BigDecimal.ZERO,
                LocalDate.now().minusDays(3), BillStatus.OVERDUE, "2026-11");

        when(billRepository.findById(1L)).thenReturn(Optional.of(bill));
        when(billRepository.save(any(Bill.class))).thenAnswer(inv -> inv.getArgument(0));

        BillResponse response = billService.recordPayment(1L, new RecordPaymentRequest(new BigDecimal("1500.00")));

        assertEquals(BillStatus.OVERDUE, response.status());
        assertEquals(0, new BigDecimal("1500.00").compareTo(response.paidAmount()));
        assertEquals(0, new BigDecimal("3500.00").compareTo(response.pendingAmount()));
    }

    @Test
    void getOwnerSummary_emptyBillsReturnsZerosWithoutNulls() {
        when(billRepository.findByTenancy_Room_Owner_IdOrderByCreatedAtDesc(1L)).thenReturn(List.of());

        OwnerSummaryResponse summary = billService.getOwnerSummary(1L, null);

        assertEquals(0, summary.totalBills());
        assertEquals(BigDecimal.ZERO, summary.totalBilledAmount());
        assertEquals(BigDecimal.ZERO, summary.totalCollectedAmount());
        assertEquals(BigDecimal.ZERO, summary.totalPendingAmount());
        assertEquals(0, summary.paidCount());
        assertEquals(0, summary.unpaidCount());
        assertEquals(0, summary.partialCount());
        assertEquals(0, summary.overdueCount());
    }

    @Test
    void getOwnerSummary_aggregatesMixedStatusesAccurately() {
        Room room = createRoom(1L, "101", new BigDecimal("8000.00"), 100.0);
        Tenancy tenancy = createTenancy(10L, room, 2L, "Amit");

        Bill paid = createBill(1L, tenancy, new BigDecimal("5000.00"), new BigDecimal("5000.00"),
                LocalDate.now().plusDays(5), BillStatus.PAID, "2026-12");
        Bill unpaid = createBill(2L, tenancy, new BigDecimal("4000.00"), BigDecimal.ZERO,
                LocalDate.now().plusDays(5), BillStatus.UNPAID, "2026-12");
        Bill partial = createBill(3L, tenancy, new BigDecimal("6000.00"), new BigDecimal("2500.00"),
                LocalDate.now().plusDays(5), BillStatus.PARTIAL, "2026-12");
        Bill overdue = createBill(4L, tenancy, new BigDecimal("3000.00"), new BigDecimal("500.00"),
                LocalDate.now().minusDays(2), BillStatus.OVERDUE, "2026-12");

        when(billRepository.findByTenancy_Room_Owner_IdAndBillingMonth(1L, "2026-12"))
                .thenReturn(List.of(paid, unpaid, partial, overdue));

        OwnerSummaryResponse summary = billService.getOwnerSummary(1L, "2026-12");

        assertEquals(4, summary.totalBills());
        assertEquals(0, new BigDecimal("18000.00").compareTo(summary.totalBilledAmount()));
        assertEquals(0, new BigDecimal("8000.00").compareTo(summary.totalCollectedAmount()));
        assertEquals(0, new BigDecimal("10000.00").compareTo(summary.totalPendingAmount()));
        assertEquals(1, summary.paidCount());
        assertEquals(1, summary.unpaidCount());
        assertEquals(1, summary.partialCount());
        assertEquals(1, summary.overdueCount());
    }
}
