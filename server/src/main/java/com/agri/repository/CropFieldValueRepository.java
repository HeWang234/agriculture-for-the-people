package com.agri.repository;

import com.agri.entity.CropFieldValue;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

/** 作物字段值与依据仓储。 */
public interface CropFieldValueRepository extends JpaRepository<CropFieldValue, Long> {

    List<CropFieldValue> findByCropIdOrderBySortOrderAsc(String cropId);

    List<CropFieldValue> findAllByOrderByCropIdAscSortOrderAsc();

    Optional<CropFieldValue> findByCropIdAndFieldKey(String cropId, String fieldKey);

    @Transactional
    void deleteByCropId(String cropId);
}
