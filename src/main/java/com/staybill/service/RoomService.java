package com.staybill.service;

import com.staybill.dto.CreateRoomRequest;
import com.staybill.dto.RoomResponse;
import com.staybill.entity.Role;
import com.staybill.entity.Room;
import com.staybill.entity.User;
import com.staybill.repository.RoomRepository;
import com.staybill.repository.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.List;

@Service
public class RoomService {

    private final RoomRepository roomRepository;
    private final UserRepository userRepository;

    public RoomService(RoomRepository roomRepository, UserRepository userRepository) {
        this.roomRepository = roomRepository;
        this.userRepository = userRepository;
    }

    @Transactional
    public RoomResponse createRoom(Long ownerId, CreateRoomRequest request) {
        User owner = userRepository.findById(ownerId)
                .orElseThrow(() -> new IllegalArgumentException("Owner not found with id: " + ownerId));

        if (owner.getRole() != Role.OWNER) {
            throw new IllegalArgumentException("Only users with OWNER role can create rooms");
        }

        if (roomRepository.existsByOwnerIdAndRoomNumber(ownerId, request.roomNumber())) {
            throw new IllegalArgumentException("Room " + request.roomNumber() + " already exists for this owner");
        }

        Room room = new Room();
        room.setOwner(owner);
        room.setRoomNumber(request.roomNumber());
        room.setCapacity(request.capacity());
        room.setRentPerBed(request.rentPerBed());
        room.setLastMeterReading(request.lastMeterReading() != null ? request.lastMeterReading() : 0.0);

        Room saved = roomRepository.save(room);
        return RoomResponse.from(saved);
    }

    @Transactional(readOnly = true)
    public List<RoomResponse> getRoomsByOwner(Long ownerId) {
        if (!userRepository.existsById(ownerId)) {
            throw new IllegalArgumentException("Owner not found with id: " + ownerId);
        }
        return roomRepository.findByOwnerId(ownerId)
                .stream()
                .map(RoomResponse::from)
                .toList();
    }
}