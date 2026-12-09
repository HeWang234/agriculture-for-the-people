package com.agri.repository;

import com.agri.entity.SiteCropField;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

/** 作物字段定义仓储（同时是作物字段键的白名单）。 */
public interface SiteCropFieldRepository extends JpaRepository<SiteCropField, Long> {

    List<SiteCropField> findAllByOrderBySortOrderAsc();
}
