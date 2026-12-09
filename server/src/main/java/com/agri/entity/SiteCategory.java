package com.agri.entity;

import javax.persistence.Column;
import javax.persistence.Entity;
import javax.persistence.Id;
import javax.persistence.Table;

/**
 * 站点分类（对应 {@code site.categories[]}）。
 *
 * <p>{@code id} 是业务主键（如 {@code policy}），同时被 {@link Source#getCategory()} 引用。
 * {@code sortOrder} 保留前端数组顺序。
 */
@Entity
@Table(name = "site_category")
public class SiteCategory {

    @Id
    @Column(name = "id", length = 64, nullable = false)
    private String id;

    @Column(name = "label", length = 200, nullable = false)
    private String label = "";

    @Column(name = "description", length = 500)
    private String desc = "";

    @Column(name = "sort_order", nullable = false)
    private int sortOrder;

    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public String getLabel() {
        return label;
    }

    public void setLabel(String label) {
        this.label = label == null ? "" : label;
    }

    public String getDesc() {
        return desc;
    }

    public void setDesc(String desc) {
        this.desc = desc == null ? "" : desc;
    }

    public int getSortOrder() {
        return sortOrder;
    }

    public void setSortOrder(int sortOrder) {
        this.sortOrder = sortOrder;
    }
}
