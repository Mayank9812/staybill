package com.staybill.entity;

import jakarta.persistence.*;
import java.math.BigDecimal;

@Entity
@Table(
        name = "rooms",
        uniqueConstraints = @UniqueConstraint(columnNames = {"owner_id", "room_number"})
)
public class Room {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "owner_id", nullable = false)
    private User owner;

    @Column(name = "room_number", nullable = false, length = 20)
    private String roomNumber;

    @Column(nullable = false)
    private Integer capacity;

    @Column(name = "rent_per_bed", nullable = false, precision = 10, scale = 2)
    private BigDecimal rentPerBed;

    @Column(name = "last_meter_reading", nullable = false)
    private Double lastMeterReading = 0.0;

    public Room() {}

    // Getters & Setters
    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public User getOwner() { return owner; }
    public void setOwner(User owner) { this.owner = owner; }

    public String getRoomNumber() { return roomNumber; }
    public void setRoomNumber(String roomNumber) { this.roomNumber = roomNumber; }

    public Integer getCapacity() { return capacity; }
    public void setCapacity(Integer capacity) { this.capacity = capacity; }

    public BigDecimal getRentPerBed() { return rentPerBed; }
    public void setRentPerBed(BigDecimal rentPerBed) { this.rentPerBed = rentPerBed; }

    public Double getLastMeterReading() { return lastMeterReading; }
    public void setLastMeterReading(Double lastMeterReading) { this.lastMeterReading = lastMeterReading; }
}