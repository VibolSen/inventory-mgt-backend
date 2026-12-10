package com.inventory.backend.model;

import com.inventory.backend.model.enums.ReturnDisposition;
import jakarta.persistence.*;
import lombok.*;

@Entity
@Table(name = "order_return_items")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class OrderReturnItem {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "order_return_id", nullable = false)
    private OrderReturn orderReturn;

    @ManyToOne(fetch = FetchType.EAGER, optional = false)
    @JoinColumn(name = "product_id", nullable = false)
    private Product product;

    @Column(nullable = false)
    private Integer quantity;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    @Builder.Default
    private ReturnDisposition disposition = ReturnDisposition.PENDING_INSPECTION;

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "target_location_id")
    private StorageLocation targetLocation;

    @Column(name = "inspection_notes", length = 500)
    private String inspectionNotes;
}
