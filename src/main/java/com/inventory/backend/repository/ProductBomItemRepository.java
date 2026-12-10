package com.inventory.backend.repository;

import com.inventory.backend.model.ProductBomItem;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface ProductBomItemRepository extends JpaRepository<ProductBomItem, Long> {
    List<ProductBomItem> findByParentProductIdOrderByIdAsc(Long parentProductId);
    Optional<ProductBomItem> findByParentProductIdAndComponentProductId(Long parentProductId, Long componentProductId);
    boolean existsByParentProductId(Long parentProductId);
    boolean existsByComponentProductId(Long componentProductId);
}
