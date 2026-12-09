package com.agri.dto;

/**
 * 内容条目的<b>请求体</b>专用 DTO。
 *
 * <p>与 {@link DataPayload.ContentDto} 刻意分离：输出 DTO 的字段带默认值（空串），
 * 若直接用它接收请求体，Jackson 会把「请求未提供该字段」与「请求显式传空串」
 * 混淆成同一个值，导致更新时的合并语义失效（原 Node 版用
 * {@code Object.assign({}, list[index], body)}，未提供的键不会覆盖原值）。
 *
 * <p>这里的字段全部默认 {@code null}，因此：
 * <ul>
 *   <li>{@code null} = 请求未提供 → 保持原值</li>
 *   <li>{@code ""} = 请求显式清空 → 覆盖为空串</li>
 * </ul>
 */
public class ContentRequest {

    private String id;
    private String title;
    private String kind;
    private String sourceId;
    private String origin;
    private String attribution;
    private String body;
    private java.util.List<String> tags;
    private String updated;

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
        this.title = title;
    }

    public String getKind() {
        return kind;
    }

    public void setKind(String kind) {
        this.kind = kind;
    }

    public String getSourceId() {
        return sourceId;
    }

    public void setSourceId(String sourceId) {
        this.sourceId = sourceId;
    }

    public String getOrigin() {
        return origin;
    }

    public void setOrigin(String origin) {
        this.origin = origin;
    }

    public String getAttribution() {
        return attribution;
    }

    public void setAttribution(String attribution) {
        this.attribution = attribution;
    }

    public String getBody() {
        return body;
    }

    public void setBody(String body) {
        this.body = body;
    }

    public java.util.List<String> getTags() {
        return tags;
    }

    public void setTags(java.util.List<String> tags) {
        this.tags = tags;
    }

    public String getUpdated() {
        return updated;
    }

    public void setUpdated(String updated) {
        this.updated = updated;
    }
}
