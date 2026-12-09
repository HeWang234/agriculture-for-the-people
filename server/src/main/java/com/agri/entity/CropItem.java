package com.agri.entity;

import javax.persistence.Column;
import javax.persistence.Entity;
import javax.persistence.Id;
import javax.persistence.Table;

/**
 * 作物条目主表（对应 {@code data/crops.json} 的标量字段）。
 *
 * <p>原 JSON 中的三个复合结构拆到子表：
 * <ul>
 *   <li>{@code aliases[]} → {@link CropAlias}</li>
 *   <li>{@code fields{}} / {@code evidence{}} → {@link CropFieldValue}</li>
 *   <li>{@code linkedSources[]} → {@link CropLinkedSource}</li>
 * </ul>
 * 这样既保留字段顺序，又能让校验层用 SQL 约束键的合法性。
 */
@Entity
@Table(name = "crop_item")
public class CropItem {

    @Id
    @Column(name = "id", length = 64, nullable = false)
    private String id;

    @Column(name = "name", length = 200, nullable = false)
    private String name = "";

    @Column(name = "status", length = 40, nullable = false)
    private String status = "draft";

    @Column(name = "note", length = 4000)
    private String note = "";

    @Column(name = "sort_order", nullable = false)
    private int sortOrder;

    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name == null ? "" : name;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status == null || status.isEmpty() ? "draft" : status;
    }

    public String getNote() {
        return note;
    }

    public void setNote(String note) {
        this.note = note == null ? "" : note;
    }

    public int getSortOrder() {
        return sortOrder;
    }

    public void setSortOrder(int sortOrder) {
        this.sortOrder = sortOrder;
    }
}
