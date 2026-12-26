package com.staybill.controller;

import com.staybill.dto.CreateRoomRequest;
import com.staybill.dto.RoomResponse;
import com.staybill.service.RoomService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import java.util.List;

@RestController
@RequestMapping("/api/owners/{ownerId}/rooms")
public class RoomController {

    private final RoomService roomService;

    public RoomController(RoomService roomService) {
        this.roomService = roomService;
    }

    @PostMapping
    public ResponseEntity<RoomResponse> createRoom(
            @PathVariable Long ownerId,
            @Valid @RequestBody CreateRoomRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(roomService.createRoom(ownerId, request));
    }

    @GetMapping
    public ResponseEntity<List<RoomResponse>> getRoomsByOwner(@PathVariable Long ownerId) {
        return ResponseEntity.ok(roomService.getRoomsByOwner(ownerId));
    }
}