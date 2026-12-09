package com.agri.repository;

import com.agri.entity.CropLinkedSource;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/** 作物关联来源仓储。 */
public interface CropLinkedSourceRepository extends JpaRepository<CropLinkedSource, Long> {

    List<CropLinkedSource> findByCropIdOrderBySortOrderAsc(String cropId);

    List<CropLinkedSource> findAllByOrderByCropIdAscSortOrderAsc();

    @Transactional
    void deleteByCropId(String cropId);
}
