package com.agri.entity;

import javax.persistence.Column;
import javax.persistence.Entity;
import javax.persistence.GeneratedValue;
import javax.persistence.GenerationType;
import javax.persistence.Id;
import javax.persistence.Table;

/**
 * 作物关联来源（对应 {@code crops[].linkedSources[]}）。
 *
 * <p>只存来源 id 字符串，不建外键：原 JSON 中该数组是纯 id 列表，
 * 且校验层并未要求 id 必须存在于 sources（与 content.sourceId 不同）。
 * 这里刻意保持一致，避免引入原版没有的约束导致导入失败。
 */
@Entity
@Table(name = "crop_linked_source")
public class CropLinkedSource {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Long id;

    @Column(name = "crop_id", length = 64, nullable = false)
    private String cropId;

    @Column(name = "source_id", length = 64, nullable = false)
    private String sourceId;

    @Column(name = "sort_order", nullable = false)
    private int sortOrder;

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getCropId() {
        return cropId;
    }

    public void setCropId(String cropId) {
        this.cropId = cropId;
    }

    public String getSourceId() {
        return sourceId;
    }

    public void setSourceId(String sourceId) {
        this.sourceId = sourceId;
    }

    public int getSortOrder() {
        return sortOrder;
    }

    public void setSortOrder(int sortOrder) {
        this.sortOrder = sortOrder;
    }
}
