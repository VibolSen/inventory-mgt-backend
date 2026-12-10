package com.inventory.backend.repository;

import com.inventory.backend.model.SupplierInvoice;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface SupplierInvoiceRepository extends JpaRepository<SupplierInvoice, Long> {
    List<SupplierInvoice> findAllByOrderByCreatedAtDesc();
    List<SupplierInvoice> findBySupplierIdOrderByCreatedAtDesc(Long supplierId);
}
