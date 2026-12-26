package com.staybill.repository;

import com.staybill.entity.Room;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface RoomRepository extends JpaRepository<Room, Long> {
    List<Room> findByOwnerId(Long ownerId);
    boolean existsByOwnerIdAndRoomNumber(Long ownerId, String roomNumber);
}