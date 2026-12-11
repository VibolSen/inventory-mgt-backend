package com.inventory.backend.service;

import com.inventory.backend.dto.UserDTO;
import com.inventory.backend.dto.UserRequest;
import com.inventory.backend.exception.InvalidOperationException;
import com.inventory.backend.exception.ResourceNotFoundException;
import com.inventory.backend.model.User;
import com.inventory.backend.model.enums.Role;
import com.inventory.backend.model.enums.UserStatus;
import com.inventory.backend.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class UserService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    public List<UserDTO> searchUsers(Role role, UserStatus status, String query) {
        String cleanQuery = (query != null && !query.trim().isEmpty()) ? query.trim() : null;
        return userRepository.searchUsers(role, status, cleanQuery).stream()
                .map(this::toDTO)
                .collect(Collectors.toList());
    }

    public List<UserDTO> getAllUsers() {
        return userRepository.findAll().stream()
                .map(this::toDTO)
                .collect(Collectors.toList());
    }

    public UserDTO getUserById(Long id) {
        return toDTO(findEntityById(id));
    }

    public User findEntityById(Long id) {
        return userRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("User not found with ID: " + id));
    }

    @Transactional
    public UserDTO createUser(UserRequest request) {
        if (request.getUsername() == null || request.getUsername().trim().isEmpty()) {
            throw new InvalidOperationException("Username is required.");
        }
        if (request.getFullName() == null || request.getFullName().trim().isEmpty()) {
            throw new InvalidOperationException("Full name is required.");
        }
        if (userRepository.existsByUsernameIgnoreCase(request.getUsername().trim())) {
            throw new InvalidOperationException("Username '" + request.getUsername() + "' is already taken.");
        }
        if (request.getEmail() != null && !request.getEmail().trim().isEmpty()) {
            if (userRepository.existsByEmailIgnoreCase(request.getEmail().trim())) {
                throw new InvalidOperationException("Email '" + request.getEmail() + "' is already registered.");
            }
        }

        String rawPassword = (request.getPassword() != null && !request.getPassword().trim().isEmpty())
                ? request.getPassword() : "123456";

        User user = User.builder()
                .username(request.getUsername().trim().toLowerCase())
                .password(passwordEncoder.encode(rawPassword))
                .fullName(request.getFullName().trim())
                .email(request.getEmail() != null && !request.getEmail().trim().isEmpty() ? request.getEmail().trim() : null)
                .phone(request.getPhone() != null ? request.getPhone().trim() : null)
                .role(request.getRole() != null ? request.getRole() : Role.WAREHOUSE_STAFF)
                .status(request.getStatus() != null ? request.getStatus() : UserStatus.ACTIVE)
                .supplierId(request.getSupplierId())
                .assignedWarehouseId(request.getAssignedWarehouseId())
                .build();

        return toDTO(userRepository.save(user));
    }

    @Transactional
    public UserDTO updateUser(Long id, UserRequest request) {
        User user = findEntityById(id);

        if (request.getUsername() != null && !request.getUsername().trim().equalsIgnoreCase(user.getUsername())) {
            if (userRepository.existsByUsernameIgnoreCase(request.getUsername().trim())) {
                throw new InvalidOperationException("Username '" + request.getUsername() + "' is already taken.");
            }
            user.setUsername(request.getUsername().trim().toLowerCase());
        }

        if (request.getEmail() != null && !request.getEmail().trim().isEmpty()) {
            if (!request.getEmail().trim().equalsIgnoreCase(user.getEmail()) && userRepository.existsByEmailIgnoreCase(request.getEmail().trim())) {
                throw new InvalidOperationException("Email '" + request.getEmail() + "' is already registered.");
            }
            user.setEmail(request.getEmail().trim());
        }

        if (request.getPassword() != null && !request.getPassword().trim().isEmpty()) {
            user.setPassword(passwordEncoder.encode(request.getPassword()));
        }

        if (request.getFullName() != null) user.setFullName(request.getFullName().trim());
        if (request.getPhone() != null) user.setPhone(request.getPhone().trim());
        if (request.getRole() != null) user.setRole(request.getRole());
        if (request.getStatus() != null) user.setStatus(request.getStatus());
        if (request.getSupplierId() != null) user.setSupplierId(request.getSupplierId());
        if (request.getAssignedWarehouseId() != null) user.setAssignedWarehouseId(request.getAssignedWarehouseId());

        return toDTO(userRepository.save(user));
    }

    @Transactional
    public void deleteUser(Long id) {
        User user = findEntityById(id);
        user.setStatus(UserStatus.INACTIVE);
        userRepository.save(user);
    }

    public UserDTO toDTO(User u) {
        return UserDTO.builder()
                .id(u.getId())
                .username(u.getUsername())
                .fullName(u.getFullName())
                .email(u.getEmail())
                .phone(u.getPhone())
                .role(u.getRole())
                .status(u.getStatus())
                .supplierId(u.getSupplierId())
                .assignedWarehouseId(u.getAssignedWarehouseId())
                .createdAt(u.getCreatedAt())
                .updatedAt(u.getUpdatedAt())
                .build();
    }
}
