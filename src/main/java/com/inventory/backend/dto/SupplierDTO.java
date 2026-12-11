package com.inventory.backend.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SupplierDTO {
    private Long id;
    @NotBlank(message = "Supplier name is required")
    private String name;
    private String nameKm;
    private String contactPerson;
    @Email(message = "Invalid supplier email format")
    private String email;
    private String phone;
    private String address;
    private String paymentTerms;
    private String notes;
    private Long productCount;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
