package com.inventory.backend.service;

import com.inventory.backend.dto.NotificationDTO;
import com.inventory.backend.exception.ResourceNotFoundException;
import com.inventory.backend.model.InventoryLot;
import com.inventory.backend.model.Notification;
import com.inventory.backend.model.Product;
import com.inventory.backend.model.Shipment;
import com.inventory.backend.model.StockTransaction;
import com.inventory.backend.model.enums.*;
import com.inventory.backend.repository.*;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class NotificationService {

    private final NotificationRepository notificationRepository;
    private final ProductRepository productRepository;
    private final InventoryLotRepository lotRepository;
    private final ShipmentRepository shipmentRepository;
    private final StockTransactionRepository stockTransactionRepository;
    private final RealtimeEventService realtimeEventService;
    private final SettingsService settingsService;
    private final ExternalAlertDispatcher externalAlertDispatcher;

    public List<NotificationDTO> getNotifications(boolean unreadOnly) {
        List<Notification> list = unreadOnly
                ? notificationRepository.findByReadFlagFalseOrderByCreatedAtDesc()
                : notificationRepository.findAllByOrderByCreatedAtDesc();
        return list.stream().map(this::toDTO).collect(Collectors.toList());
    }

    public long getUnreadCount() {
        return notificationRepository.countByReadFlagFalse();
    }

    @Transactional
    public NotificationDTO markRead(Long id) {
        Notification n = notificationRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Notification not found: " + id));
        n.setReadFlag(true);
        return toDTO(notificationRepository.save(n));
    }

    @Transactional
    public int markAllRead() {
        List<Notification> unread = notificationRepository.findByReadFlagFalseOrderByCreatedAtDesc();
        for (Notification n : unread) {
            n.setReadFlag(true);
            notificationRepository.save(n);
        }
        return unread.size();
    }

    /**
     * Scans live inventory state and emits deduplicated proactive alerts for:
     * 1) Low-stock products
     * 2) Lots expiring within 30 days
     * 3) Overdue pending/partial shipments
     * 4) Pending stock adjustment approvals
     */
    @Transactional
    public int runProactiveAlertScan(int expiryWindowDays) {
        int created = 0;
        int window = expiryWindowDays > 0 ? expiryWindowDays : 30;
        LocalDate today = LocalDate.now();

        // 1. Low-stock products
        for (Product p : productRepository.findLowStockProducts()) {
            String ref = "PROD-" + p.getId();
            if (!notificationRepository.existsByCategoryAndReferenceIdAndReadFlagFalse(NotificationCategory.LOW_STOCK, ref)) {
                NotificationSeverity sev = p.getStockQuantity() == 0
                        ? NotificationSeverity.CRITICAL
                        : NotificationSeverity.WARNING;
                notificationRepository.save(Notification.builder()
                        .category(NotificationCategory.LOW_STOCK)
                        .severity(sev)
                        .title("Low Stock: " + p.getSku() + " — " + p.getName())
                        .message("Current stock is " + p.getStockQuantity() + " (min level: " + p.getMinStockLevel() + ").")
                        .referenceType("PRODUCT")
                        .referenceId(ref)
                        .build());
                created++;
            }
        }

        // 2. Expiring lots
        for (InventoryLot lot : lotRepository.findExpiringOnOrBefore(today.plusDays(window))) {
            String ref = "LOT-" + lot.getId();
            if (!notificationRepository.existsByCategoryAndReferenceIdAndReadFlagFalse(NotificationCategory.EXPIRING_LOT, ref)) {
                boolean expired = lot.getExpiryDate() != null && lot.getExpiryDate().isBefore(today);
                notificationRepository.save(Notification.builder()
                        .category(NotificationCategory.EXPIRING_LOT)
                        .severity(expired ? NotificationSeverity.CRITICAL : NotificationSeverity.WARNING)
                        .title((expired ? "Expired Lot: " : "Expiring Soon: ") + lot.getLotNumber())
                        .message(lot.getProduct().getSku() + " (" + lot.getQuantity() + " units) expires on " + lot.getExpiryDate() + ".")
                        .referenceType("LOT")
                        .referenceId(ref)
                        .build());
                created++;
            }
        }

        // 3. Overdue shipments
        for (Shipment s : shipmentRepository.findAll()) {
            boolean open = s.getStatus() == ShipmentStatus.PENDING || s.getStatus() == ShipmentStatus.PARTIALLY_RECEIVED;
            if (open && s.getExpectedDate() != null && s.getExpectedDate().isBefore(today)) {
                String ref = "SHP-" + s.getId();
                if (!notificationRepository.existsByCategoryAndReferenceIdAndReadFlagFalse(NotificationCategory.OVERDUE_SHIPMENT, ref)) {
                    notificationRepository.save(Notification.builder()
                            .category(NotificationCategory.OVERDUE_SHIPMENT)
                            .severity(NotificationSeverity.WARNING)
                            .title("Overdue Shipment: " + s.getShipmentNumber())
                            .message("Supplier " + s.getSupplier().getName() + " shipment was expected on " + s.getExpectedDate() + ".")
                            .referenceType("SHIPMENT")
                            .referenceId(ref)
                            .build());
                    created++;
                }
            }
        }

        // 4. Pending stock adjustment approvals
        for (StockTransaction tx : stockTransactionRepository.findByApprovalStatusOrderByCreatedAtDesc(ApprovalStatus.PENDING_APPROVAL)) {
            String ref = "ADJ-" + tx.getId();
            if (!notificationRepository.existsByCategoryAndReferenceIdAndReadFlagFalse(NotificationCategory.PENDING_APPROVAL, ref)) {
                notificationRepository.save(Notification.builder()
                        .category(NotificationCategory.PENDING_APPROVAL)
                        .severity(NotificationSeverity.INFO)
                        .title("Approval Needed: " + tx.getProduct().getSku())
                        .message("Stock adjustment of " + tx.getQuantityChanged() + " units requires supervisor sign-off.")
                        .referenceType("STOCK_ADJUSTMENT")
                        .referenceId(ref)
                        .build());
                created++;
            }
        }

        if (created > 0) {
            realtimeEventService.broadcast("NOTIFICATION_CREATED", java.util.Map.of("generated", created));
            externalAlertDispatcher.dispatchAlertAsync(
                    settingsService.getSettings(),
                    created + " New Inventory Alert(s)",
                    "Proactive scan detected " + created + " new alert(s) requiring attention."
            );
        }
        return created;
    }

    private NotificationDTO toDTO(Notification n) {
        return NotificationDTO.builder()
                .id(n.getId())
                .category(n.getCategory())
                .severity(n.getSeverity())
                .title(n.getTitle())
                .message(n.getMessage())
                .referenceType(n.getReferenceType())
                .referenceId(n.getReferenceId())
                .read(Boolean.TRUE.equals(n.getReadFlag()))
                .createdAt(n.getCreatedAt())
                .build();
    }
}
