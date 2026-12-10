package com.inventory.backend.model;

import com.inventory.backend.model.enums.LocationType;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDateTime;

@Entity
@Table(name = "storage_locations", indexes = {
    @Index(name = "idx_locations_code", columnList = "code"),
    @Index(name = "idx_locations_warehouse_id", columnList = "warehouse_id"),
    @Index(name = "idx_locations_type", columnList = "type")
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class StorageLocation {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "warehouse_id", nullable = false)
    private Warehouse warehouse;

    @Column(nullable = false, unique = true, length = 60)
    private String code;

    @Column(length = 30)
    private String zone;

    @Column(length = 30)
    private String aisle;

    @Column(length = 30)
    private String shelf;

    @Column(length = 30)
    private String bin;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    @Builder.Default
    private LocationType type = LocationType.STORAGE;

    @Column(name = "max_capacity")
    private Integer maxCapacity;

    @Column(nullable = false)
    @Builder.Default
    private Boolean active = true;

    @CreationTimestamp
    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at")
    private LocalDateTime updatedAt;
}
