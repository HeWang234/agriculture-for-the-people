package com.agri.entity;

import javax.persistence.Column;
import javax.persistence.Entity;
import javax.persistence.GeneratedValue;
import javax.persistence.GenerationType;
import javax.persistence.Id;
import javax.persistence.Table;

/**
 * 作物字段定义（对应 {@code site.cropFields[]}）。
 *
 * <p>{@code fieldKey} 是业务键（如 {@code sowing}），被 {@link CropFieldValue} 与
 * {@link CropEvidence} 引用。校验规则要求作物 {@code fields} 中不得出现未定义的键，
 * 因此这张表同时是字段白名单。
 */
@Entity
@Table(name = "site_crop_field")
public class SiteCropField {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Long id;

    @Column(name = "field_key", length = 64, nullable = false, unique = true)
    private String fieldKey;

    @Column(name = "label", length = 200, nullable = false)
    private String label = "";

    @Column(name = "sort_order", nullable = false)
    private int sortOrder;

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getFieldKey() {
        return fieldKey;
    }

    public void setFieldKey(String fieldKey) {
        this.fieldKey = fieldKey;
    }

    public String getLabel() {
        return label;
    }

    public void setLabel(String label) {
        this.label = label == null ? "" : label;
    }

    public int getSortOrder() {
        return sortOrder;
    }

    public void setSortOrder(int sortOrder) {
        this.sortOrder = sortOrder;
    }
}
