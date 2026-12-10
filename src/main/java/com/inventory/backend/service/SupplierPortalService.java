package com.inventory.backend.service;

import com.inventory.backend.dto.*;
import com.inventory.backend.exception.InvalidOperationException;
import com.inventory.backend.exception.ResourceNotFoundException;
import com.inventory.backend.model.Product;
import com.inventory.backend.model.Shipment;
import com.inventory.backend.model.SupplierAsn;
import com.inventory.backend.model.SupplierInvoice;
import com.inventory.backend.model.enums.ThreeWayMatchStatus;
import com.inventory.backend.repository.*;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class SupplierPortalService {

    private final SupplierAsnRepository asnRepository;
    private final SupplierInvoiceRepository invoiceRepository;
    private final ShipmentRepository shipmentRepository;
    private final ProductRepository productRepository;

    public List<SupplierAsnDTO> getAsns(Long supplierId) {
        List<SupplierAsn> list = supplierId != null
                ? asnRepository.findBySupplierIdOrderByCreatedAtDesc(supplierId)
                : asnRepository.findAllByOrderByCreatedAtDesc();
        return list.stream().map(this::toAsnDTO).collect(Collectors.toList());
    }

    public List<SupplierInvoiceDTO> getInvoices(Long supplierId) {
        List<SupplierInvoice> list = supplierId != null
                ? invoiceRepository.findBySupplierIdOrderByCreatedAtDesc(supplierId)
                : invoiceRepository.findAllByOrderByCreatedAtDesc();
        return list.stream().map(this::toInvoiceDTO).collect(Collectors.toList());
    }

    @Transactional
    public SupplierAsnDTO submitAsn(SupplierAsnRequest request) {
        if (request == null || request.getShipmentId() == null) {
            throw new InvalidOperationException("shipmentId is required.");
        }
        if (request.getShippedQuantity() == null || request.getShippedQuantity() <= 0) {
            throw new InvalidOperationException("shippedQuantity must be positive.");
        }

        Shipment shipment = shipmentRepository.findById(request.getShipmentId())
                .orElseThrow(() -> new ResourceNotFoundException("Shipment/PO not found: " + request.getShipmentId()));

        if (request.getTrackingNumber() != null && !request.getTrackingNumber().isBlank()) {
            shipment.setTrackingNumber(request.getTrackingNumber().trim());
        }
        if (request.getEstimatedArrivalDate() != null) {
            shipment.setExpectedDate(request.getEstimatedArrivalDate());
        }
        shipmentRepository.save(shipment);

        SupplierAsn asn = SupplierAsn.builder()
                .asnNumber("ASN-" + System.currentTimeMillis())
                .shipment(shipment)
                .supplier(shipment.getSupplier())
                .carrierName(request.getCarrierName())
                .trackingNumber(request.getTrackingNumber())
                .estimatedArrivalDate(request.getEstimatedArrivalDate())
                .shippedQuantity(request.getShippedQuantity())
                .notes(request.getNotes())
                .build();

        return toAsnDTO(asnRepository.save(asn));
    }

    @Transactional
    public SupplierInvoiceDTO submitInvoice(SupplierInvoiceRequest request) {
        if (request == null || request.getShipmentId() == null) {
            throw new InvalidOperationException("shipmentId is required.");
        }
        if (request.getInvoiceNumber() == null || request.getInvoiceNumber().isBlank()) {
            throw new InvalidOperationException("invoiceNumber is required.");
        }
        if (request.getInvoicedQuantity() == null || request.getInvoicedQuantity() <= 0) {
            throw new InvalidOperationException("invoicedQuantity must be positive.");
        }
        if (request.getInvoicedAmount() == null || request.getInvoicedAmount().compareTo(BigDecimal.ZERO) < 0) {
            throw new InvalidOperationException("invoicedAmount must be >= 0.");
        }

        Shipment shipment = shipmentRepository.findById(request.getShipmentId())
                .orElseThrow(() -> new ResourceNotFoundException("Shipment/PO not found: " + request.getShipmentId()));

        int receivedQty = shipment.getItems().stream()
                .mapToInt(i -> i.getReceivedQuantity() != null ? i.getReceivedQuantity() : 0)
                .sum();
        BigDecimal poAmount = shipment.getTotalCost() != null ? shipment.getTotalCost() : BigDecimal.ZERO;

        ThreeWayMatchStatus matchStatus;
        if (!request.getInvoicedQuantity().equals(receivedQty)) {
            matchStatus = ThreeWayMatchStatus.QUANTITY_MISMATCH;
        } else if (request.getInvoicedAmount().subtract(poAmount).abs().compareTo(new BigDecimal("0.01")) > 0) {
            matchStatus = ThreeWayMatchStatus.PRICE_MISMATCH;
        } else {
            matchStatus = ThreeWayMatchStatus.MATCHED;
        }

        SupplierInvoice invoice = SupplierInvoice.builder()
                .invoiceNumber(request.getInvoiceNumber().trim())
                .shipment(shipment)
                .supplier(shipment.getSupplier())
                .invoicedQuantity(request.getInvoicedQuantity())
                .invoicedAmount(request.getInvoicedAmount())
                .poExpectedAmount(poAmount)
                .receivedQuantitySnapshot(receivedQty)
                .matchStatus(matchStatus)
                .notes(request.getNotes())
                .build();

        return toInvoiceDTO(invoiceRepository.save(invoice));
    }

    @Transactional
    public SupplierInvoiceDTO approveInvoice(Long id) {
        SupplierInvoice invoice = invoiceRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Supplier invoice not found: " + id));
        invoice.setMatchStatus(ThreeWayMatchStatus.APPROVED);
        invoice.setApprovedAt(LocalDateTime.now());
        return toInvoiceDTO(invoiceRepository.save(invoice));
    }

    @Transactional
    public SupplierInvoiceDTO disputeInvoice(Long id, String reason) {
        SupplierInvoice invoice = invoiceRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Supplier invoice not found: " + id));
        invoice.setMatchStatus(ThreeWayMatchStatus.DISPUTED);
        if (reason != null && !reason.isBlank()) {
            invoice.setNotes(reason.trim());
        }
        return toInvoiceDTO(invoiceRepository.save(invoice));
    }

    @Transactional
    public int updateSupplierLeadTime(Long supplierId, int leadTimeDays) {
        if (leadTimeDays < 0) {
            throw new InvalidOperationException("leadTimeDays cannot be negative.");
        }
        List<Product> products = productRepository.findBySupplierId(supplierId);
        for (Product p : products) {
            p.setLeadTimeDays(leadTimeDays);
            productRepository.save(p);
        }
        return products.size();
    }

    private SupplierAsnDTO toAsnDTO(SupplierAsn a) {
        return SupplierAsnDTO.builder()
                .id(a.getId())
                .asnNumber(a.getAsnNumber())
                .shipmentId(a.getShipment().getId())
                .shipmentNumber(a.getShipment().getShipmentNumber())
                .supplierId(a.getSupplier().getId())
                .supplierName(a.getSupplier().getName())
                .carrierName(a.getCarrierName())
                .trackingNumber(a.getTrackingNumber())
                .estimatedArrivalDate(a.getEstimatedArrivalDate())
                .shippedQuantity(a.getShippedQuantity())
                .notes(a.getNotes())
                .createdAt(a.getCreatedAt())
                .build();
    }

    private SupplierInvoiceDTO toInvoiceDTO(SupplierInvoice inv) {
        return SupplierInvoiceDTO.builder()
                .id(inv.getId())
                .invoiceNumber(inv.getInvoiceNumber())
                .shipmentId(inv.getShipment().getId())
                .shipmentNumber(inv.getShipment().getShipmentNumber())
                .supplierId(inv.getSupplier().getId())
                .supplierName(inv.getSupplier().getName())
                .invoicedQuantity(inv.getInvoicedQuantity())
                .invoicedAmount(inv.getInvoicedAmount())
                .poExpectedAmount(inv.getPoExpectedAmount())
                .receivedQuantitySnapshot(inv.getReceivedQuantitySnapshot())
                .matchStatus(inv.getMatchStatus())
                .notes(inv.getNotes())
                .approvedAt(inv.getApprovedAt())
                .createdAt(inv.getCreatedAt())
                .build();
    }
}
