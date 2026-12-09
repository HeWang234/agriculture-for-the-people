package com.agri.repository;

import com.agri.entity.SiteConfig;
import org.springframework.data.jpa.repository.JpaRepository;

/** 站点配置仓储（单行表）。 */
public interface SiteConfigRepository extends JpaRepository<SiteConfig, Long> {
}
