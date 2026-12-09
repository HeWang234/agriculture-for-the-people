package com.agri.entity;

import javax.persistence.Column;
import javax.persistence.Entity;
import javax.persistence.Id;
import javax.persistence.Table;

/**
 * 来源条目（对应 {@code data/sources.json}）。
 *
 * <p>字段与原 JSON 一一对应：{@code licenseUrl} 允许为空串，
 * {@code reuse} 与 {@code availability} 的合法取值由校验层约束。
 */
@Entity
@Table(name = "source_item")
public class SourceItem {

    @Id
    @Column(name = "id", length = 64, nullable = false)
    private String id;

    @Column(name = "name", length = 300, nullable = false)
    private String name = "";

    @Column(name = "category", length = 64, nullable = false)
    private String category = "";

    @Column(name = "org", length = 300)
    private String org = "";

    @Column(name = "url", length = 1000, nullable = false)
    private String url = "";

    @Column(name = "summary", length = 2000)
    private String summary = "";

    @Column(name = "license", length = 500)
    private String license = "";

    @Column(name = "license_url", length = 1000)
    private String licenseUrl = "";

    @Column(name = "reuse", length = 40, nullable = false)
    private String reuse = "";

    @Column(name = "availability", length = 40, nullable = false)
    private String availability = "";

    @Column(name = "note", length = 4000)
    private String note = "";

    @Column(name = "checked", length = 20)
    private String checked = "";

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

    public String getCategory() {
        return category;
    }

    public void setCategory(String category) {
        this.category = category == null ? "" : category;
    }

    public String getOrg() {
        return org;
    }

    public void setOrg(String org) {
        this.org = org == null ? "" : org;
    }

    public String getUrl() {
        return url;
    }

    public void setUrl(String url) {
        this.url = url == null ? "" : url;
    }

    public String getSummary() {
        return summary;
    }

    public void setSummary(String summary) {
        this.summary = summary == null ? "" : summary;
    }

    public String getLicense() {
        return license;
    }

    public void setLicense(String license) {
        this.license = license == null ? "" : license;
    }

    public String getLicenseUrl() {
        return licenseUrl;
    }

    public void setLicenseUrl(String licenseUrl) {
        this.licenseUrl = licenseUrl == null ? "" : licenseUrl;
    }

    public String getReuse() {
        return reuse;
    }

    public void setReuse(String reuse) {
        this.reuse = reuse == null ? "" : reuse;
    }

    public String getAvailability() {
        return availability;
    }

    public void setAvailability(String availability) {
        this.availability = availability == null ? "" : availability;
    }

    public String getNote() {
        return note;
    }

    public void setNote(String note) {
        this.note = note == null ? "" : note;
    }

    public String getChecked() {
        return checked;
    }

    public void setChecked(String checked) {
        this.checked = checked == null ? "" : checked;
    }

    public int getSortOrder() {
        return sortOrder;
    }

    public void setSortOrder(int sortOrder) {
        this.sortOrder = sortOrder;
    }
}
