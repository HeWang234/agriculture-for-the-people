package com.agri.repository;

import com.agri.entity.SiteCategory;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

/** 站点分类仓储。 */
public interface SiteCategoryRepository extends JpaRepository<SiteCategory, String> {

    List<SiteCategory> findAllByOrderBySortOrderAsc();
}
