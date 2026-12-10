package com.inventory.backend.model;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDateTime;

@Entity
@Table(
    name = "product_uom_conversions",
    uniqueConstraints = {
        @UniqueConstraint(name = "uk_product_uom_name", columnNames = {"product_id", "uom_name"})
    },
    indexes = {
        @Index(name = "idx_uom_product_id", columnList = "product_id"),
        @Index(name = "idx_uom_barcode", columnList = "barcode")
    }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ProductUomConversion {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "product_id", nullable = false)
    private Product product;

    @Column(name = "uom_name", nullable = false, length = 30)
    private String uomName;

    @Column(unique = true, length = 100)
    private String barcode;

    @Column(name = "conversion_factor", nullable = false)
    private Integer conversionFactor;

    @Column(nullable = false)
    @Builder.Default
    private Boolean active = true;

    @CreationTimestamp
    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;
}
