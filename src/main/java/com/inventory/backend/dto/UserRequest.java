package com.inventory.backend.dto;

import com.inventory.backend.model.enums.Role;
import com.inventory.backend.model.enums.UserStatus;
import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class UserRequest {
    private String username;
    private String password;
    private String fullName;
    private String email;
    private String phone;
    private Role role;
    private UserStatus status;
    private Long supplierId;
    private Long assignedWarehouseId;
}
