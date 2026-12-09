package com.agri.entity;

import javax.persistence.Column;
import javax.persistence.Entity;
import javax.persistence.GeneratedValue;
import javax.persistence.GenerationType;
import javax.persistence.Id;
import javax.persistence.Table;

/**
 * 作物字段值与依据（对应 {@code crops[].fields{}} 与 {@code crops[].evidence{}}）。
 *
 * <p>两者共用一张表：{@code fieldValue} 存正文，{@code evidence} 存依据/出处。
 * 原 JSON 中两个 Map 的键集合完全一致（实测 5 个作物均为 7 键，无缺失无多余），
 * 因此合并存储不会丢失信息。
 *
 * <p>{@code fieldKey} 必须在 {@link SiteCropField} 中存在，由校验层保证。
 * {@code sortOrder} 保留键顺序，使前端渲染与原 JSON 一致。
 */
@Entity
@Table(name = "crop_field_value")
public class CropFieldValue {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Long id;

    @Column(name = "crop_id", length = 64, nullable = false)
    private String cropId;

    @Column(name = "field_key", length = 64, nullable = false)
    private String fieldKey;

    @Column(name = "field_value", length = 8000)
    private String fieldValue = "";

    @Column(name = "evidence", length = 8000)
    private String evidence = "";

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

    public String getFieldKey() {
        return fieldKey;
    }

    public void setFieldKey(String fieldKey) {
        this.fieldKey = fieldKey;
    }

    public String getFieldValue() {
        return fieldValue;
    }

    public void setFieldValue(String fieldValue) {
        this.fieldValue = fieldValue == null ? "" : fieldValue;
    }

    public String getEvidence() {
        return evidence;
    }

    public void setEvidence(String evidence) {
        this.evidence = evidence == null ? "" : evidence;
    }

    public int getSortOrder() {
        return sortOrder;
    }

    public void setSortOrder(int sortOrder) {
        this.sortOrder = sortOrder;
    }
}
