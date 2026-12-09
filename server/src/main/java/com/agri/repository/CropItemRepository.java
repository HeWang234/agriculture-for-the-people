package com.agri.repository;

import com.agri.entity.CropItem;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

/** 作物主表仓储。 */
public interface CropItemRepository extends JpaRepository<CropItem, String> {

    List<CropItem> findAllByOrderBySortOrderAsc();
}
