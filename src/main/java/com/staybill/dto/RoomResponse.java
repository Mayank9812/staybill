package com.staybill.dto;

import com.staybill.entity.Room;
import java.math.BigDecimal;

public record RoomResponse(
        Long id,
        Long ownerId,
        String roomNumber,
        Integer capacity,
        BigDecimal rentPerBed,
        Double lastMeterReading
) {
    public static RoomResponse from(Room room) {
        return new RoomResponse(
                room.getId(),
                room.getOwner().getId(),
                room.getRoomNumber(),
                room.getCapacity(),
                room.getRentPerBed(),
                room.getLastMeterReading()
        );
    }
}