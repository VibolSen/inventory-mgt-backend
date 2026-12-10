package com.inventory.backend.repository;

import com.inventory.backend.model.StorageLocation;
import com.inventory.backend.model.enums.LocationType;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface StorageLocationRepository extends JpaRepository<StorageLocation, Long> {
    List<StorageLocation> findByWarehouseIdOrderByCodeAsc(Long warehouseId);
    List<StorageLocation> findByActiveTrueOrderByCodeAsc();
    List<StorageLocation> findByTypeAndActiveTrueOrderByCodeAsc(LocationType type);
    Optional<StorageLocation> findByCodeIgnoreCase(String code);
    boolean existsByCodeIgnoreCase(String code);
}
