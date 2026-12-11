package com.inventory.backend.dto;

import com.inventory.backend.model.enums.Role;
import com.inventory.backend.model.enums.UserStatus;
import lombok.*;

import java.time.LocalDateTime;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class UserDTO {
    private Long id;
    private String username;
    private String fullName;
    private String email;
    private String phone;
    private Role role;
    private UserStatus status;
    private Long supplierId;
    private Long assignedWarehouseId;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
