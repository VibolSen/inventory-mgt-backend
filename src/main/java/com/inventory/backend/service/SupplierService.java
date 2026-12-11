package com.inventory.backend.service;

import com.inventory.backend.dto.SupplierDTO;
import com.inventory.backend.exception.ResourceNotFoundException;
import com.inventory.backend.model.Supplier;
import com.inventory.backend.repository.ProductRepository;
import com.inventory.backend.repository.SupplierRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class SupplierService {

    private final SupplierRepository supplierRepository;
    private final ProductRepository productRepository;

    public List<SupplierDTO> getAllSuppliers(String query) {
        List<Supplier> suppliers;
        if (query != null && !query.trim().isEmpty()) {
            suppliers = supplierRepository.searchSuppliers(query.trim());
        } else {
            suppliers = supplierRepository.findAll();
        }
        return suppliers.stream()
                .map(this::toDTO)
                .collect(Collectors.toList());
    }

    public SupplierDTO getSupplierById(Long id) {
        Supplier supplier = findEntityById(id);
        return toDTO(supplier);
    }

    public Supplier findEntityById(Long id) {
        return supplierRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Supplier not found with ID: " + id));
    }

    @Transactional
    public SupplierDTO createSupplier(SupplierDTO dto) {
        Supplier supplier = Supplier.builder()
                .name(dto.getName())
                .nameKm(dto.getNameKm() != null && !dto.getNameKm().trim().isEmpty() ? dto.getNameKm().trim() : null)
                .contactPerson(dto.getContactPerson())
                .email(dto.getEmail())
                .phone(dto.getPhone())
                .address(dto.getAddress())
                .paymentTerms(dto.getPaymentTerms())
                .notes(dto.getNotes())
                .build();
        return toDTO(supplierRepository.save(supplier));
    }

    @Transactional
    public SupplierDTO updateSupplier(Long id, SupplierDTO dto) {
        Supplier supplier = findEntityById(id);
        supplier.setName(dto.getName());
        supplier.setNameKm(dto.getNameKm() != null && !dto.getNameKm().trim().isEmpty() ? dto.getNameKm().trim() : null);
        supplier.setContactPerson(dto.getContactPerson());
        supplier.setEmail(dto.getEmail());
        supplier.setPhone(dto.getPhone());
        supplier.setAddress(dto.getAddress());
        supplier.setPaymentTerms(dto.getPaymentTerms());
        supplier.setNotes(dto.getNotes());
        return toDTO(supplierRepository.save(supplier));
    }

    @Transactional
    public void deleteSupplier(Long id) {
        Supplier supplier = findEntityById(id);
        supplierRepository.delete(supplier);
    }

    public SupplierDTO toDTO(Supplier supplier) {
        long count = productRepository.findBySupplierId(supplier.getId()).size();
        return SupplierDTO.builder()
                .id(supplier.getId())
                .name(supplier.getName())
                .nameKm(supplier.getNameKm())
                .contactPerson(supplier.getContactPerson())
                .email(supplier.getEmail())
                .phone(supplier.getPhone())
                .address(supplier.getAddress())
                .paymentTerms(supplier.getPaymentTerms())
                .notes(supplier.getNotes())
                .productCount(count)
                .createdAt(supplier.getCreatedAt())
                .updatedAt(supplier.getUpdatedAt())
                .build();
    }
}
