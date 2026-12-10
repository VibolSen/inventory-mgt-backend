package com.inventory.backend.model;

import jakarta.persistence.*;
import lombok.*;

@Entity
@Table(name = "cycle_count_items")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CycleCountItem {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "session_id", nullable = false)
    private CycleCountSession session;

    @ManyToOne(fetch = FetchType.EAGER, optional = false)
    @JoinColumn(name = "product_id", nullable = false)
    private Product product;

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "location_id")
    private StorageLocation location;

    @Column(name = "expected_quantity", nullable = false)
    private Integer expectedQuantity;

    @Column(name = "counted_quantity")
    private Integer countedQuantity;

    @Column(name = "recounted_quantity")
    private Integer recountedQuantity;

    @Column(name = "variance")
    private Integer variance;

    @Column(name = "recount_required", nullable = false)
    @Builder.Default
    private Boolean recountRequired = false;

    @Column(nullable = false)
    @Builder.Default
    private Boolean reconciled = false;

    @Column(length = 500)
    private String notes;
}
