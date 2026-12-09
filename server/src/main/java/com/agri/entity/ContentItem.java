package com.agri.entity;

import javax.persistence.Column;
import javax.persistence.Entity;
import javax.persistence.Id;
import javax.persistence.Table;

/**
 * 内容条目（对应 {@code data/content.json}）。
 *
 * <p>{@code body} 实测最长 2098 字符且含换行，列宽给到 20000 以留余量。
 * {@code sourceId} 允许空串（原数据中有 2 条），此时表示未关联来源。
 * {@code tags[]} 由 {@link ContentTag} 承载。
 */
@Entity
@Table(name = "content_item")
public class ContentItem {

    @Id
    @Column(name = "id", length = 64, nullable = false)
    private String id;

    @Column(name = "title", length = 500, nullable = false)
    private String title = "";

    @Column(name = "kind", length = 100, nullable = false)
    private String kind = "其他";

    @Column(name = "source_id", length = 64)
    private String sourceId = "";

    @Column(name = "origin", length = 40, nullable = false)
    private String origin = "source";

    @Column(name = "attribution", length = 4000)
    private String attribution = "";

    @Column(name = "body", length = 20000)
    private String body = "";

    @Column(name = "updated", length = 20)
    private String updated = "";

    @Column(name = "sort_order", nullable = false)
    private int sortOrder;

    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title == null ? "" : title;
    }

    public String getKind() {
        return kind;
    }

    public void setKind(String kind) {
        this.kind = kind == null || kind.isEmpty() ? "其他" : kind;
    }

    public String getSourceId() {
        return sourceId;
    }

    public void setSourceId(String sourceId) {
        this.sourceId = sourceId == null ? "" : sourceId;
    }

    public String getOrigin() {
        return origin;
    }

    public void setOrigin(String origin) {
        this.origin = origin == null || origin.isEmpty() ? "source" : origin;
    }

    public String getAttribution() {
        return attribution;
    }

    public void setAttribution(String attribution) {
        this.attribution = attribution == null ? "" : attribution;
    }

    public String getBody() {
        return body;
    }

    public void setBody(String body) {
        this.body = body == null ? "" : body;
    }

    public String getUpdated() {
        return updated;
    }

    public void setUpdated(String updated) {
        this.updated = updated == null ? "" : updated;
    }

    public int getSortOrder() {
        return sortOrder;
    }

    public void setSortOrder(int sortOrder) {
        this.sortOrder = sortOrder;
    }
}
