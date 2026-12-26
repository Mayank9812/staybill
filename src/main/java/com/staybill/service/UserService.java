package com.staybill.service;

import com.staybill.dto.CreateUserRequest;
import com.staybill.dto.UserResponse;
import com.staybill.entity.User;
import com.staybill.repository.UserRepository;
import org.springframework.stereotype.Service;
import java.util.List;

@Service
public class UserService {

    private final UserRepository userRepository;

    // Constructor Injection (Industry standard, field @Autowired se better)
    public UserService(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    public UserResponse createUser(CreateUserRequest request) {
        if (userRepository.existsByEmail(request.email())) {
            throw new IllegalArgumentException("Email already registered: " + request.email());
        }

        User user = new User();
        user.setName(request.name());
        user.setEmail(request.email());
        // Abhi temporary plain password; next step mein Spring Security add karke BCrypt hash karenge
        user.setPasswordHash(request.password());
        user.setPhone(request.phone());
        user.setRole(request.role());

        User saved = userRepository.save(user);
        return UserResponse.from(saved);
    }

    public List<UserResponse> getAllUsers() {
        return userRepository.findAll()
                .stream()
                .map(UserResponse::from)
                .toList();
    }
}