package com.inventory.backend.repository;

import com.inventory.backend.model.SupplierAsn;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface SupplierAsnRepository extends JpaRepository<SupplierAsn, Long> {
    List<SupplierAsn> findAllByOrderByCreatedAtDesc();
    List<SupplierAsn> findBySupplierIdOrderByCreatedAtDesc(Long supplierId);
}
