package com.inventory.backend.service;

import com.inventory.backend.dto.UserDTO;
import com.inventory.backend.exception.InvalidOperationException;
import com.inventory.backend.model.SystemSetting;
import com.inventory.backend.model.User;
import com.inventory.backend.repository.SystemSettingRepository;
import com.inventory.backend.repository.UserRepository;
import com.inventory.backend.security.CurrentUserService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class SettingsService {

    private final SystemSettingRepository settingRepository;
    private final CurrentUserService currentUserService;
    private final UserRepository userRepository;
    private final UserService userService;
    private final PasswordEncoder passwordEncoder;
    private final ExternalAlertDispatcher externalAlertDispatcher;

    @Transactional
    public SystemSetting getSettings() {
        return settingRepository.findAll().stream().findFirst()
                .orElseGet(() -> settingRepository.save(SystemSetting.builder().build()));
    }

    @Transactional
    public SystemSetting updateSettings(SystemSetting incoming) {
        SystemSetting current = getSettings();
        if (incoming.getCompanyName() != null && !incoming.getCompanyName().isBlank()) {
            current.setCompanyName(incoming.getCompanyName().trim());
        }
        if (incoming.getCompanyEmail() != null) current.setCompanyEmail(incoming.getCompanyEmail().trim());
        if (incoming.getCompanyPhone() != null) current.setCompanyPhone(incoming.getCompanyPhone().trim());
        if (incoming.getCompanyAddress() != null) current.setCompanyAddress(incoming.getCompanyAddress().trim());
        if (incoming.getDefaultCurrency() != null && !incoming.getDefaultCurrency().isBlank()) {
            current.setDefaultCurrency(incoming.getDefaultCurrency().trim().toUpperCase());
        }
        if (incoming.getDefaultTimezone() != null && !incoming.getDefaultTimezone().isBlank()) {
            current.setDefaultTimezone(incoming.getDefaultTimezone().trim());
        }
        if (incoming.getLowStockThresholdDefault() != null && incoming.getLowStockThresholdDefault() >= 0) {
            current.setLowStockThresholdDefault(incoming.getLowStockThresholdDefault());
        }
        if (incoming.getAdjustmentApprovalThreshold() != null
                && incoming.getAdjustmentApprovalThreshold().compareTo(BigDecimal.ZERO) >= 0) {
            current.setAdjustmentApprovalThreshold(incoming.getAdjustmentApprovalThreshold());
        }
        if (incoming.getExpiryWarningDays() != null && incoming.getExpiryWarningDays() >= 1) {
            current.setExpiryWarningDays(incoming.getExpiryWarningDays());
        }
        if (incoming.getEnableScheduledAlerts() != null) {
            current.setEnableScheduledAlerts(incoming.getEnableScheduledAlerts());
        }
        if (incoming.getEnableBlindCycleCounts() != null) {
            current.setEnableBlindCycleCounts(incoming.getEnableBlindCycleCounts());
        }
        if (incoming.getEnableExternalAlerts() != null) {
            current.setEnableExternalAlerts(incoming.getEnableExternalAlerts());
        }
        if (incoming.getAlertEmailRecipients() != null) {
            current.setAlertEmailRecipients(incoming.getAlertEmailRecipients().trim());
        }
        if (incoming.getSlackWebhookUrl() != null) {
            current.setSlackWebhookUrl(incoming.getSlackWebhookUrl().trim());
        }
        if (incoming.getTelegramBotToken() != null) {
            current.setTelegramBotToken(incoming.getTelegramBotToken().trim());
        }
        if (incoming.getTelegramChatId() != null) {
            current.setTelegramChatId(incoming.getTelegramChatId().trim());
        }
        return settingRepository.save(current);
    }

    public Map<String, String> sendTestExternalAlert() {
        SystemSetting settings = getSettings();
        return externalAlertDispatcher.dispatchAlertSync(
                settings,
                "Test Alert Notification",
                "This is a live test alert triggered from Inventory IMS System Settings."
        );
    }

    @Transactional
    public UserDTO updateMyProfile(Map<String, String> body) {
        User user = currentUserService.getCurrentUser();
        if (user == null) {
            throw new InvalidOperationException("No authenticated user found.");
        }
        if (body.get("fullName") != null && !body.get("fullName").isBlank()) {
            user.setFullName(body.get("fullName").trim());
        }
        if (body.get("email") != null) {
            user.setEmail(body.get("email").trim());
        }
        if (body.get("phone") != null) {
            user.setPhone(body.get("phone").trim());
        }

        String newPass = body.get("newPassword");
        if (newPass != null && !newPass.isBlank()) {
            String currentPass = body.get("currentPassword");
            if (currentPass == null || !passwordEncoder.matches(currentPass, user.getPassword())) {
                throw new InvalidOperationException("Current password is incorrect.");
            }
            if (newPass.length() < 6) {
                throw new InvalidOperationException("New password must be at least 6 characters.");
            }
            user.setPassword(passwordEncoder.encode(newPass));
        }

        return userService.toDTO(userRepository.save(user));
    }
}
