package com.inventory.backend.dto;

import com.inventory.backend.model.enums.AdjustmentReasonCode;
import com.inventory.backend.model.enums.ApprovalStatus;
import com.inventory.backend.model.enums.TransactionType;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class StockTransactionDTO {
    private Long id;
    private Long productId;
    private String productName;
    private String productSku;
    private TransactionType type;
    private Integer beforeBalance;
    private Integer quantityChanged;
    private Integer balanceAfter;
    private AdjustmentReasonCode reasonCode;
    private String deviceId;
    private BigDecimal financialImpact;
    private ApprovalStatus approvalStatus;
    private Long approvedByUserId;
    private String approvedByUserName;
    private LocalDateTime approvedAt;
    private String approvalNotes;
    private String referenceType;
    private String referenceId;
    private Long userId;
    private String userName;
    private String notes;
    private LocalDateTime createdAt;
}
