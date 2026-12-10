package com.inventory.backend.model;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDateTime;

@Entity
@Table(
    name = "inventory_balances",
    uniqueConstraints = {
        @UniqueConstraint(name = "uk_balance_product_location", columnNames = {"product_id", "location_id"})
    },
    indexes = {
        @Index(name = "idx_balance_product_id", columnList = "product_id"),
        @Index(name = "idx_balance_location_id", columnList = "location_id")
    }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class InventoryBalance {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "product_id", nullable = false)
    private Product product;

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "location_id", nullable = false)
    private StorageLocation location;

    @Column(name = "on_hand_qty", nullable = false)
    @Builder.Default
    private Integer onHandQty = 0;

    @Column(name = "reserved_qty", nullable = false)
    @Builder.Default
    private Integer reservedQty = 0;

    @Column(name = "in_transit_qty", nullable = false)
    @Builder.Default
    private Integer inTransitQty = 0;

    @UpdateTimestamp
    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    @Transient
    public int getAvailableToPromiseQty() {
        int onHand = onHandQty != null ? onHandQty : 0;
        int reserved = reservedQty != null ? reservedQty : 0;
        return Math.max(0, onHand - reserved);
    }
}
