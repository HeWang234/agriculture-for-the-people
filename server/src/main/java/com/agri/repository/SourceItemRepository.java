package com.agri.repository;

import com.agri.entity.SourceItem;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

/** 来源条目仓储。 */
public interface SourceItemRepository extends JpaRepository<SourceItem, String> {

    List<SourceItem> findAllByOrderBySortOrderAsc();
}
