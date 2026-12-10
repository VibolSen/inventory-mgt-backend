package com.inventory.backend.model;

import com.fasterxml.jackson.annotation.JsonManagedReference;
import com.inventory.backend.model.enums.ShipmentStatus;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "shipments", indexes = {
    @Index(name = "idx_shipments_number", columnList = "shipment_number"),
    @Index(name = "idx_shipments_supplier_id", columnList = "supplier_id"),
    @Index(name = "idx_shipments_user_id", columnList = "user_id"),
    @Index(name = "idx_shipments_status", columnList = "status")
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Shipment {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "shipment_number", nullable = false, unique = true, length = 50)
    private String shipmentNumber;

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "supplier_id", nullable = false)
    private Supplier supplier;

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "user_id")
    private User user;

    @Column(name = "tracking_number", length = 100)
    private String trackingNumber;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    @Builder.Default
    private ShipmentStatus status = ShipmentStatus.PENDING;

    @Column(name = "total_cost", precision = 12, scale = 2)
    @Builder.Default
    private BigDecimal totalCost = BigDecimal.ZERO;

    @Column(length = 10)
    @Builder.Default
    private String currency = "USD";

    @Column(name = "exchange_rate", precision = 12, scale = 4)
    @Builder.Default
    private BigDecimal exchangeRate = BigDecimal.ONE;

    @Column(name = "freight_cost", precision = 12, scale = 2)
    @Builder.Default
    private BigDecimal freightCost = BigDecimal.ZERO;

    @Column(name = "customs_duty", precision = 12, scale = 2)
    @Builder.Default
    private BigDecimal customsDuty = BigDecimal.ZERO;

    @Column(name = "insurance_cost", precision = 12, scale = 2)
    @Builder.Default
    private BigDecimal insuranceCost = BigDecimal.ZERO;

    @Column(name = "expected_date")
    private LocalDate expectedDate;

    @Column(name = "received_date")
    private LocalDateTime receivedDate;

    @Column(length = 500)
    private String notes;

    @OneToMany(mappedBy = "shipment", cascade = CascadeType.ALL, orphanRemoval = true)
    @JsonManagedReference
    @Builder.Default
    private List<ShipmentItem> items = new ArrayList<>();

    @CreationTimestamp
    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    public void addItem(ShipmentItem item) {
        items.add(item);
        item.setShipment(this);
    }
}
