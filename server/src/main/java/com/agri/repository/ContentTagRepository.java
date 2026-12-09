package com.agri.repository;

import com.agri.entity.ContentTag;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/** 内容标签仓储。 */
public interface ContentTagRepository extends JpaRepository<ContentTag, Long> {

    List<ContentTag> findByContentIdOrderBySortOrderAsc(String contentId);

    List<ContentTag> findAllByOrderByContentIdAscSortOrderAsc();

    @Transactional
    void deleteByContentId(String contentId);
}
