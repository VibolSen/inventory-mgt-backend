package com.inventory.backend.controller;

import com.inventory.backend.dto.ApiResponse;
import com.inventory.backend.dto.UserDTO;
import com.inventory.backend.model.SystemSetting;
import com.inventory.backend.service.SettingsService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/settings")
@RequiredArgsConstructor
public class SettingsController {

    private final SettingsService settingsService;

    @GetMapping
    public ResponseEntity<ApiResponse<SystemSetting>> getSettings() {
        return ResponseEntity.ok(ApiResponse.ok(settingsService.getSettings()));
    }

    @PutMapping
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<ApiResponse<SystemSetting>> updateSettings(@RequestBody SystemSetting request) {
        return ResponseEntity.ok(ApiResponse.ok("System settings updated", settingsService.updateSettings(request)));
    }

    @PutMapping("/profile")
    public ResponseEntity<ApiResponse<UserDTO>> updateMyProfile(@RequestBody Map<String, String> body) {
        return ResponseEntity.ok(ApiResponse.ok("Profile updated", settingsService.updateMyProfile(body)));
    }

    @PostMapping("/alerts/test")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<ApiResponse<Map<String, String>>> testExternalAlerts() {
        return ResponseEntity.ok(ApiResponse.ok("Test alert dispatch completed", settingsService.sendTestExternalAlert()));
    }
}
