package com.inventory.backend.service;

import com.inventory.backend.dto.UomConversionDTO;
import com.inventory.backend.dto.UomConversionRequest;
import com.inventory.backend.exception.InvalidOperationException;
import com.inventory.backend.exception.ResourceNotFoundException;
import com.inventory.backend.model.Product;
import com.inventory.backend.model.ProductUomConversion;
import com.inventory.backend.repository.ProductRepository;
import com.inventory.backend.repository.ProductUomConversionRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class UomConversionService {

    private final ProductUomConversionRepository conversionRepository;
    private final ProductRepository productRepository;

    public List<UomConversionDTO> getConversions(Long productId) {
        List<ProductUomConversion> list = productId != null
                ? conversionRepository.findByProductIdAndActiveTrueOrderByConversionFactorAsc(productId)
                : conversionRepository.findByActiveTrueOrderByProductIdAscConversionFactorAsc();
        return list.stream().map(this::toDTO).collect(Collectors.toList());
    }

    public UomConversionDTO getByBarcode(String barcode) {
        ProductUomConversion conv = conversionRepository.findByBarcodeIgnoreCase(barcode.trim())
                .orElseThrow(() -> new ResourceNotFoundException("UOM conversion not found for barcode: " + barcode));
        return toDTO(conv);
    }

    @Transactional
    public UomConversionDTO createConversion(UomConversionRequest request) {
        if (request.getProductId() == null) {
            throw new InvalidOperationException("Product ID is required.");
        }
        if (request.getUomName() == null || request.getUomName().trim().isEmpty()) {
            throw new InvalidOperationException("UOM name (e.g. CASE, PALLET) is required.");
        }
        if (request.getConversionFactor() == null || request.getConversionFactor() <= 1) {
            throw new InvalidOperationException("Conversion factor must be greater than 1.");
        }

        Product product = productRepository.findById(request.getProductId())
                .orElseThrow(() -> new ResourceNotFoundException("Product not found with ID: " + request.getProductId()));

        String cleanUom = request.getUomName().trim().toUpperCase();
        if (conversionRepository.existsByProductIdAndUomNameIgnoreCase(product.getId(), cleanUom)) {
            throw new InvalidOperationException("UOM '" + cleanUom + "' already exists for product " + product.getSku());
        }

        String cleanBarcode = (request.getBarcode() != null && !request.getBarcode().trim().isEmpty())
                ? request.getBarcode().trim()
                : null;
        if (cleanBarcode != null && conversionRepository.existsByBarcodeIgnoreCase(cleanBarcode)) {
            throw new InvalidOperationException("Carton/pallet barcode '" + cleanBarcode + "' is already assigned.");
        }

        ProductUomConversion saved = conversionRepository.save(ProductUomConversion.builder()
                .product(product)
                .uomName(cleanUom)
                .barcode(cleanBarcode)
                .conversionFactor(request.getConversionFactor())
                .active(true)
                .build());

        return toDTO(saved);
    }

    @Transactional
    public void deleteConversion(Long id) {
        ProductUomConversion conv = conversionRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("UOM conversion not found with ID: " + id));
        conv.setActive(false);
        conversionRepository.save(conv);
    }

    /**
     * Resolves the multiplier to convert a given UOM into base selling units for a product.
     */
    public int resolveConversionFactor(Product product, String uomName) {
        if (uomName == null || uomName.trim().isEmpty()) {
            return 1;
        }
        String clean = uomName.trim();
        if (product.getUnitOfMeasure() != null && clean.equalsIgnoreCase(product.getUnitOfMeasure())) {
            return 1;
        }
        return conversionRepository.findByProductIdAndUomNameIgnoreCase(product.getId(), clean)
                .filter(ProductUomConversion::getActive)
                .map(ProductUomConversion::getConversionFactor)
                .orElseThrow(() -> new InvalidOperationException(
                        "No active UOM conversion '" + clean + "' configured for product " + product.getSku()));
    }

    public UomConversionDTO toDTO(ProductUomConversion c) {
        return UomConversionDTO.builder()
                .id(c.getId())
                .productId(c.getProduct().getId())
                .productSku(c.getProduct().getSku())
                .productName(c.getProduct().getName())
                .baseUom(c.getProduct().getUnitOfMeasure())
                .uomName(c.getUomName())
                .barcode(c.getBarcode())
                .conversionFactor(c.getConversionFactor())
                .active(c.getActive())
                .build();
    }
}
