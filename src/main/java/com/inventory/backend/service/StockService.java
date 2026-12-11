package com.inventory.backend.service;

import com.inventory.backend.dto.AdjustmentApprovalRequest;
import com.inventory.backend.dto.PagedResponse;
import com.inventory.backend.dto.StockAdjustmentRequest;
import com.inventory.backend.dto.StockTransactionDTO;
import com.inventory.backend.exception.InsufficientStockException;
import com.inventory.backend.exception.InvalidOperationException;
import com.inventory.backend.exception.ResourceNotFoundException;
import com.inventory.backend.model.Product;
import com.inventory.backend.model.StockTransaction;
import com.inventory.backend.model.User;
import com.inventory.backend.model.enums.AdjustmentReasonCode;
import com.inventory.backend.model.enums.ApprovalStatus;
import com.inventory.backend.model.enums.TransactionType;
import com.inventory.backend.repository.ProductRepository;
import com.inventory.backend.repository.StockTransactionRepository;
import com.inventory.backend.repository.UserRepository;
import com.inventory.backend.security.CustomUserDetails;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.PageRequest;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.List;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class StockService {

    private final ProductRepository productRepository;
    private final StockTransactionRepository stockTransactionRepository;
    private final UserRepository userRepository;
    private final WebhookDispatcherService webhookDispatcherService;
    private final RealtimeEventService realtimeEventService;

    @Value("${inventory.adjustment.approval-threshold:500.00}")
    private BigDecimal approvalThreshold;

    /**
     * Deduct stock for a product (e.g. on sale checkout)
     */
    @Transactional
    public StockTransaction deductStock(Product product, int quantity, String referenceType, String referenceId, String notes) {
        if (quantity <= 0) {
            throw new InvalidOperationException("Deduction quantity must be greater than zero.");
        }
        int beforeBalance = product.getStockQuantity();
        if (beforeBalance < quantity) {
            throw new InsufficientStockException("Insufficient stock for product '" + product.getName() +
                    "' (SKU: " + product.getSku() + "). Requested: " + quantity + ", Available: " + beforeBalance);
        }

        int newStock = beforeBalance - quantity;
        product.setStockQuantity(newStock);
        productRepository.save(product);

        StockTransaction transaction = StockTransaction.builder()
                .product(product)
                .user(resolveAuthenticatedUser())
                .type(TransactionType.SALE)
                .beforeBalance(beforeBalance)
                .quantityChanged(-quantity)
                .balanceAfter(newStock)
                .reasonCode(AdjustmentReasonCode.SALE)
                .financialImpact(calculateImpact(product, quantity))
                .approvalStatus(ApprovalStatus.APPROVED)
                .referenceType(referenceType)
                .referenceId(referenceId)
                .notes(notes)
                .build();

        return stockTransactionRepository.save(transaction);
    }

    /**
     * Increment stock for a product (e.g. on shipment check-in)
     */
    @Transactional
    public StockTransaction incrementStock(Product product, int quantity, String referenceType, String referenceId, String notes) {
        if (quantity <= 0) {
            return null;
        }

        int beforeBalance = product.getStockQuantity();
        int newStock = beforeBalance + quantity;
        product.setStockQuantity(newStock);
        productRepository.save(product);

        StockTransaction transaction = StockTransaction.builder()
                .product(product)
                .user(resolveAuthenticatedUser())
                .type(TransactionType.RECEIVING)
                .beforeBalance(beforeBalance)
                .quantityChanged(quantity)
                .balanceAfter(newStock)
                .reasonCode(AdjustmentReasonCode.RECEIVING)
                .financialImpact(calculateImpact(product, quantity))
                .approvalStatus(ApprovalStatus.APPROVED)
                .referenceType(referenceType)
                .referenceId(referenceId)
                .notes(notes)
                .build();

        return stockTransactionRepository.save(transaction);
    }

    /**
     * Record damage / audit transaction
     */
    @Transactional
    public StockTransaction recordDamagedStock(Product product, int quantity, String referenceType, String referenceId, String notes) {
        if (quantity <= 0) {
            return null;
        }

        int currentBalance = product.getStockQuantity();
        StockTransaction transaction = StockTransaction.builder()
                .product(product)
                .user(resolveAuthenticatedUser())
                .type(TransactionType.DAMAGE)
                .beforeBalance(currentBalance)
                .quantityChanged(0) // Damaged during receiving does not add to usable stock
                .balanceAfter(currentBalance)
                .reasonCode(AdjustmentReasonCode.DAMAGE)
                .financialImpact(calculateImpact(product, quantity))
                .approvalStatus(ApprovalStatus.APPROVED)
                .referenceType(referenceType)
                .referenceId(referenceId)
                .notes(notes != null ? notes : ("Damaged units reported: " + quantity))
                .build();

        return stockTransactionRepository.save(transaction);
    }

    /**
     * Perform manual stock adjustment with reason codes, audit metadata,
     * and secondary approval governance for high-value adjustments.
     */
    @Transactional
    public StockTransactionDTO adjustStock(StockAdjustmentRequest request) {
        Product product = productRepository.findById(request.getProductId())
                .orElseThrow(() -> new ResourceNotFoundException("Product not found with ID: " + request.getProductId()));

        int currentStock = product.getStockQuantity();
        int newStock;
        int diff;

        if (request.getNewQuantity() != null) {
            newStock = request.getNewQuantity();
            if (newStock < 0) {
                throw new InvalidOperationException("Stock quantity cannot be negative.");
            }
            diff = newStock - currentStock;
        } else if (request.getQuantityChange() != null) {
            diff = request.getQuantityChange();
            newStock = currentStock + diff;
            if (newStock < 0) {
                throw new InvalidOperationException("Resulting stock quantity cannot be negative.");
            }
        } else {
            throw new InvalidOperationException("Either newQuantity or quantityChange must be provided.");
        }

        User actingUser = resolveActingUser(request.getUserId());
        TransactionType type = request.getType() != null ? request.getType() :
                (diff >= 0 ? TransactionType.ADJUSTMENT : TransactionType.DAMAGE);
        AdjustmentReasonCode reasonCode = request.getReasonCode() != null ? request.getReasonCode() :
                (type == TransactionType.DAMAGE ? AdjustmentReasonCode.DAMAGE : AdjustmentReasonCode.OTHER);

        BigDecimal financialImpact = calculateImpact(product, Math.abs(diff));
        boolean requiresApproval = approvalThreshold != null && financialImpact.compareTo(approvalThreshold) > 0;

        if (!requiresApproval) {
            product.setStockQuantity(newStock);
            productRepository.save(product);
        }

        StockTransaction transaction = StockTransaction.builder()
                .product(product)
                .user(actingUser)
                .type(type)
                .beforeBalance(currentStock)
                .quantityChanged(diff)
                .balanceAfter(requiresApproval ? currentStock : newStock)
                .reasonCode(reasonCode)
                .deviceId(request.getDeviceId())
                .financialImpact(financialImpact)
                .approvalStatus(requiresApproval ? ApprovalStatus.PENDING_APPROVAL : ApprovalStatus.APPROVED)
                .referenceType("MANUAL_ADJUSTMENT")
                .referenceId("ADJ-" + System.currentTimeMillis())
                .notes(request.getNotes() != null ? request.getNotes() : "Manual inventory adjustment")
                .build();

        StockTransactionDTO savedDto = toDTO(stockTransactionRepository.save(transaction));
        if (!requiresApproval) {
            webhookDispatcherService.dispatchEvent("STOCK_CHANGED", savedDto);
            realtimeEventService.broadcast("STOCK_CHANGED", savedDto);
            if (product.isLowStock()) {
                webhookDispatcherService.dispatchEvent("LOW_STOCK", savedDto);
            }
        }
        return savedDto;
    }

    /**
     * Approve a high-value stock adjustment (prohibits self-approval).
     */
    @Transactional
    public StockTransactionDTO approveAdjustment(Long transactionId, AdjustmentApprovalRequest request) {
        StockTransaction tx = stockTransactionRepository.findById(transactionId)
                .orElseThrow(() -> new ResourceNotFoundException("Stock adjustment not found with ID: " + transactionId));

        if (tx.getApprovalStatus() != ApprovalStatus.PENDING_APPROVAL) {
            throw new InvalidOperationException("Only pending adjustments can be approved. Current status: " + tx.getApprovalStatus());
        }

        User approver = resolveActingUser(request != null ? request.getApproverUserId() : null);
        if (approver != null && tx.getUser() != null && approver.getId().equals(tx.getUser().getId())) {
            throw new InvalidOperationException("Self-approval is prohibited: a different supervisor must approve this adjustment.");
        }

        Product product = productRepository.findById(tx.getProduct().getId())
                .orElseThrow(() -> new ResourceNotFoundException("Product not found with ID: " + tx.getProduct().getId()));

        int currentBalance = product.getStockQuantity();
        int updatedBalance = currentBalance + tx.getQuantityChanged();
        if (updatedBalance < 0) {
            throw new InvalidOperationException("Cannot approve adjustment: resulting stock would be negative (" + updatedBalance + ").");
        }

        product.setStockQuantity(updatedBalance);
        productRepository.save(product);

        tx.setBeforeBalance(currentBalance);
        tx.setBalanceAfter(updatedBalance);
        tx.setApprovalStatus(ApprovalStatus.APPROVED);
        tx.setApprovedBy(approver);
        tx.setApprovedAt(LocalDateTime.now());
        if (request != null && request.getNotes() != null) {
            tx.setApprovalNotes(request.getNotes());
        }

        return toDTO(stockTransactionRepository.save(tx));
    }

    /**
     * Reject a pending high-value stock adjustment without modifying stock.
     */
    @Transactional
    public StockTransactionDTO rejectAdjustment(Long transactionId, AdjustmentApprovalRequest request) {
        StockTransaction tx = stockTransactionRepository.findById(transactionId)
                .orElseThrow(() -> new ResourceNotFoundException("Stock adjustment not found with ID: " + transactionId));

        if (tx.getApprovalStatus() != ApprovalStatus.PENDING_APPROVAL) {
            throw new InvalidOperationException("Only pending adjustments can be rejected. Current status: " + tx.getApprovalStatus());
        }

        User approver = resolveActingUser(request != null ? request.getApproverUserId() : null);
        tx.setApprovalStatus(ApprovalStatus.REJECTED);
        tx.setApprovedBy(approver);
        tx.setApprovedAt(LocalDateTime.now());
        if (request != null && request.getNotes() != null) {
            tx.setApprovalNotes(request.getNotes());
        }

        return toDTO(stockTransactionRepository.save(tx));
    }

    public List<StockTransactionDTO> getPendingAdjustments() {
        return stockTransactionRepository.findByApprovalStatusOrderByCreatedAtDesc(ApprovalStatus.PENDING_APPROVAL)
                .stream()
                .map(this::toDTO)
                .collect(Collectors.toList());
    }

    public List<StockTransactionDTO> getRecentTransactions(int limit) {
        int safeLimit = Math.max(1, Math.min(limit, 500));
        return stockTransactionRepository.findAllByOrderByCreatedAtDesc(PageRequest.of(0, safeLimit))
                .getContent()
                .stream()
                .map(this::toDTO)
                .collect(Collectors.toList());
    }

    public PagedResponse<StockTransactionDTO> getTransactionsPaged(int page, int size) {
        int safeSize = Math.max(1, Math.min(size, 200));
        return PagedResponse.from(
                stockTransactionRepository.findAllByOrderByCreatedAtDesc(PageRequest.of(Math.max(0, page), safeSize)),
                this::toDTO
        );
    }

    public List<StockTransactionDTO> filterTransactions(Long productId, TransactionType type, LocalDateTime start, LocalDateTime end) {
        return stockTransactionRepository.filterTransactions(productId, type, start, end).stream()
                .map(this::toDTO)
                .collect(Collectors.toList());
    }

    private BigDecimal calculateImpact(Product product, int absQty) {
        BigDecimal unitCost = product.getCostPrice() != null ? product.getCostPrice() : BigDecimal.ZERO;
        return unitCost.multiply(BigDecimal.valueOf(absQty)).setScale(2, RoundingMode.HALF_UP);
    }

    private User resolveActingUser(Long explicitUserId) {
        // Always prioritize the authenticated SecurityContext principal so HTTP clients cannot spoof approverUserId
        User authenticated = resolveAuthenticatedUser();
        if (authenticated != null) {
            return authenticated;
        }
        if (explicitUserId != null) {
            return userRepository.findById(explicitUserId)
                    .orElseThrow(() -> new ResourceNotFoundException("User not found with ID: " + explicitUserId));
        }
        return null;
    }

    private User resolveAuthenticatedUser() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.getPrincipal() instanceof CustomUserDetails details) {
            return userRepository.findById(details.getUserId()).orElse(details.getUser());
        }
        return null;
    }

    public StockTransactionDTO toDTO(StockTransaction tx) {
        return StockTransactionDTO.builder()
                .id(tx.getId())
                .productId(tx.getProduct().getId())
                .productName(tx.getProduct().getName())
                .productSku(tx.getProduct().getSku())
                .type(tx.getType())
                .beforeBalance(tx.getBeforeBalance())
                .quantityChanged(tx.getQuantityChanged())
                .balanceAfter(tx.getBalanceAfter())
                .reasonCode(tx.getReasonCode())
                .deviceId(tx.getDeviceId())
                .financialImpact(tx.getFinancialImpact())
                .approvalStatus(tx.getApprovalStatus())
                .approvedByUserId(tx.getApprovedBy() != null ? tx.getApprovedBy().getId() : null)
                .approvedByUserName(tx.getApprovedBy() != null ? tx.getApprovedBy().getFullName() : null)
                .approvedAt(tx.getApprovedAt())
                .approvalNotes(tx.getApprovalNotes())
                .referenceType(tx.getReferenceType())
                .referenceId(tx.getReferenceId())
                .userId(tx.getUser() != null ? tx.getUser().getId() : null)
                .userName(tx.getUser() != null ? tx.getUser().getFullName() : null)
                .notes(tx.getNotes())
                .createdAt(tx.getCreatedAt())
                .build();
    }
}
