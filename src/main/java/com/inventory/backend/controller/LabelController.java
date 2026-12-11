package com.inventory.backend.controller;

import com.inventory.backend.exception.ResourceNotFoundException;
import com.inventory.backend.model.Product;
import com.inventory.backend.model.StorageLocation;
import com.inventory.backend.repository.ProductRepository;
import com.inventory.backend.repository.StorageLocationRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/labels")
@RequiredArgsConstructor
public class LabelController {

    private final ProductRepository productRepository;
    private final StorageLocationRepository locationRepository;

    @GetMapping(value = "/product/{id}/zpl", produces = MediaType.TEXT_PLAIN_VALUE)
    public ResponseEntity<String> getProductZplLabel(@PathVariable Long id) {
        Product p = productRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Product not found: " + id));
        String code = (p.getBarcode() != null && !p.getBarcode().isBlank()) ? p.getBarcode() : p.getSku();
        String safeName = p.getName().replace("^", "").replace("~", "");

        String zpl = "^XA\n"
                + "^FO30,25^A0N,28,28^FD" + safeName + "^FS\n"
                + "^FO30,60^A0N,22,22^FDSKU: " + p.getSku() + " | $" + p.getUnitPrice() + "^FS\n"
                + "^FO30,95^BY2,3,70^BCN,70,Y,N,N^FD" + code + "^FS\n"
                + "^XZ\n";

        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=label-" + p.getSku() + ".zpl")
                .contentType(MediaType.TEXT_PLAIN)
                .body(zpl);
    }

    @GetMapping(value = "/location/{id}/zpl", produces = MediaType.TEXT_PLAIN_VALUE)
    public ResponseEntity<String> getLocationZplLabel(@PathVariable Long id) {
        StorageLocation loc = locationRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Storage location not found: " + id));
        String wh = loc.getWarehouse() != null ? loc.getWarehouse().getName().replace("^", "") : "Warehouse";

        String zpl = "^XA\n"
                + "^FO30,25^A0N,26,26^FD" + wh + "^FS\n"
                + "^FO30,60^A0N,38,38^FD" + loc.getCode() + "^FS\n"
                + "^FO30,110^BQN,2,6^FDQA," + loc.getCode() + "^FS\n"
                + "^XZ\n";

        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=bin-" + loc.getCode() + ".zpl")
                .contentType(MediaType.TEXT_PLAIN)
                .body(zpl);
    }
}
