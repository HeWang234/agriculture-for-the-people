package com.agri.repository;

import com.agri.entity.ContentItem;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

/** 内容条目仓储。 */
public interface ContentItemRepository extends JpaRepository<ContentItem, String> {

    List<ContentItem> findAllByOrderBySortOrderAsc();
}
