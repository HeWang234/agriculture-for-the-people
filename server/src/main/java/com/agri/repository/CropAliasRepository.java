package com.agri.repository;

import com.agri.entity.CropAlias;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/** 作物别名仓储。 */
public interface CropAliasRepository extends JpaRepository<CropAlias, Long> {

    List<CropAlias> findByCropIdOrderBySortOrderAsc(String cropId);

    List<CropAlias> findAllByOrderByCropIdAscSortOrderAsc();

    @Transactional
    void deleteByCropId(String cropId);
}
