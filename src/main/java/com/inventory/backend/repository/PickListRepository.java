package com.inventory.backend.repository;

import com.inventory.backend.model.PickList;
import com.inventory.backend.model.enums.PickListStatus;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface PickListRepository extends JpaRepository<PickList, Long> {
    List<PickList> findAllByOrderByCreatedAtDesc();
    List<PickList> findByStatusOrderByCreatedAtDesc(PickListStatus status);
}
