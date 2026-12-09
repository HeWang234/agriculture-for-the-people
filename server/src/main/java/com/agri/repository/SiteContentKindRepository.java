package com.agri.repository;

import com.agri.entity.SiteContentKind;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

/** 内容类型选项仓储。 */
public interface SiteContentKindRepository extends JpaRepository<SiteContentKind, Long> {

    List<SiteContentKind> findAllByOrderBySortOrderAsc();
}
