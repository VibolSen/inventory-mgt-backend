package com.inventory.backend;

import com.inventory.backend.dto.UserDTO;
import com.inventory.backend.dto.UserRequest;
import com.inventory.backend.model.enums.Role;
import com.inventory.backend.model.enums.UserStatus;
import com.inventory.backend.service.UserService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@Transactional
class UserServiceTest {

    @Autowired
    private UserService userService;

    @Test
    @DisplayName("User Management: Create warehouse staff user with role and retrieve details")
    void testUserManagement() {
        UserRequest request = UserRequest.builder()
                .username("warehouse_test_" + System.currentTimeMillis())
                .password("secret123")
                .fullName("Test Warehouse Operator")
                .email("operator." + System.currentTimeMillis() + "@test.com")
                .phone("+855 12 999 001")
                .role(Role.WAREHOUSE_STAFF)
                .status(UserStatus.ACTIVE)
                .build();

        UserDTO created = userService.createUser(request);
        assertNotNull(created.getId());
        assertEquals("Test Warehouse Operator", created.getFullName());
        assertEquals(Role.WAREHOUSE_STAFF, created.getRole());
        assertEquals(UserStatus.ACTIVE, created.getStatus());

        UserDTO fetched = userService.getUserById(created.getId());
        assertEquals(created.getUsername(), fetched.getUsername());
    }
}
