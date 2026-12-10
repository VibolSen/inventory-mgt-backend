package com.inventory.backend.model;

import jakarta.persistence.*;
import lombok.*;

@Entity
@Table(name = "pick_list_items")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PickListItem {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "pick_list_id", nullable = false)
    private PickList pickList;

    @ManyToOne(fetch = FetchType.EAGER, optional = false)
    @JoinColumn(name = "product_id", nullable = false)
    private Product product;

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "location_id")
    private StorageLocation location;

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "lot_id")
    private InventoryLot lot;

    @Column(name = "requested_quantity", nullable = false)
    private Integer requestedQuantity;

    @Column(name = "picked_quantity", nullable = false)
    @Builder.Default
    private Integer pickedQuantity = 0;

    @Column(name = "packed_verified", nullable = false)
    @Builder.Default
    private Boolean packedVerified = false;

    @Column(name = "pick_order", nullable = false)
    @Builder.Default
    private Integer pickOrder = 0;
}
