package com.inventory.backend.model;

import com.inventory.backend.model.enums.ThreeWayMatchStatus;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "supplier_invoices")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SupplierInvoice {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "invoice_number", nullable = false, unique = true, length = 80)
    private String invoiceNumber;

    @ManyToOne(fetch = FetchType.EAGER, optional = false)
    @JoinColumn(name = "shipment_id", nullable = false)
    private Shipment shipment;

    @ManyToOne(fetch = FetchType.EAGER, optional = false)
    @JoinColumn(name = "supplier_id", nullable = false)
    private Supplier supplier;

    @Column(name = "invoiced_quantity", nullable = false)
    private Integer invoicedQuantity;

    @Column(name = "invoiced_amount", nullable = false, precision = 12, scale = 2)
    private BigDecimal invoicedAmount;

    @Column(name = "po_expected_amount", nullable = false, precision = 12, scale = 2)
    private BigDecimal poExpectedAmount;

    @Column(name = "received_quantity_snapshot", nullable = false)
    private Integer receivedQuantitySnapshot;

    @Enumerated(EnumType.STRING)
    @Column(name = "match_status", nullable = false, length = 30)
    @Builder.Default
    private ThreeWayMatchStatus matchStatus = ThreeWayMatchStatus.PENDING;

    @Column(length = 500)
    private String notes;

    @Column(name = "approved_at")
    private LocalDateTime approvedAt;

    @CreationTimestamp
    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;
}
