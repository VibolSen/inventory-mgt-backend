package com.inventory.backend.model;

import com.inventory.backend.model.enums.PickListStatus;
import com.inventory.backend.model.enums.PickStrategy;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "pick_lists")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PickList {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "pick_list_number", nullable = false, unique = true, length = 50)
    private String pickListNumber;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    @Builder.Default
    private PickStrategy strategy = PickStrategy.SINGLE;

    @Column(name = "routing_policy", nullable = false, length = 10)
    @Builder.Default
    private String routingPolicy = "FEFO";

    @Column(name = "order_references", length = 500)
    private String orderReferences;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    @Builder.Default
    private PickListStatus status = PickListStatus.OPEN;

    @Column(name = "carrier_name", length = 100)
    private String carrierName;

    @Column(name = "tracking_number", length = 120)
    private String trackingNumber;

    @Column(name = "shipping_label_ref", length = 255)
    private String shippingLabelRef;

    @Column(length = 500)
    private String notes;

    @Column(name = "picked_at")
    private LocalDateTime pickedAt;

    @Column(name = "packed_at")
    private LocalDateTime packedAt;

    @Column(name = "shipped_at")
    private LocalDateTime shippedAt;

    @OneToMany(mappedBy = "pickList", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.EAGER)
    @OrderBy("pickOrder ASC, id ASC")
    @Builder.Default
    private List<PickListItem> items = new ArrayList<>();

    @CreationTimestamp
    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;
}
