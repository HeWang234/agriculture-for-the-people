package com.agri.entity;

import javax.persistence.Column;
import javax.persistence.Entity;
import javax.persistence.Id;
import javax.persistence.Table;

/**
 * 站点配置（单行表，id 固定为 1）。
 *
 * <p>对应原 {@code data/site.json} 的顶层标量字段与 {@code defaults} 对象。
 * {@code categories}、{@code contentKinds}、{@code cropFields} 三组数组分别由
 * {@link SiteCategory}、{@link SiteContentKind}、{@link SiteCropField} 承载。
 */
@Entity
@Table(name = "site_config")
public class SiteConfig {

    /** 固定主键，保证单行。 */
    public static final long SINGLETON_ID = 1L;

    @Id
    @Column(name = "id", nullable = false)
    private Long id = SINGLETON_ID;

    @Column(name = "title", nullable = false, length = 200)
    private String title = "";

    @Column(name = "subtitle", length = 300)
    private String subtitle = "";

    @Column(name = "checked_date", length = 20)
    private String checkedDate = "";

    /* ---- defaults ---- */

    @Column(name = "default_theme", length = 40)
    private String defaultTheme = "light";

    @Column(name = "default_density", length = 40)
    private String defaultDensity = "comfortable";

    @Column(name = "default_only_with_content", nullable = false)
    private boolean defaultOnlyWithContent = false;

    @Column(name = "default_show_unverified", nullable = false)
    private boolean defaultShowUnverified = true;

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title == null ? "" : title;
    }

    public String getSubtitle() {
        return subtitle;
    }

    public void setSubtitle(String subtitle) {
        this.subtitle = subtitle == null ? "" : subtitle;
    }

    public String getCheckedDate() {
        return checkedDate;
    }

    public void setCheckedDate(String checkedDate) {
        this.checkedDate = checkedDate == null ? "" : checkedDate;
    }

    public String getDefaultTheme() {
        return defaultTheme;
    }

    public void setDefaultTheme(String defaultTheme) {
        this.defaultTheme = defaultTheme == null || defaultTheme.isEmpty() ? "light" : defaultTheme;
    }

    public String getDefaultDensity() {
        return defaultDensity;
    }

    public void setDefaultDensity(String defaultDensity) {
        this.defaultDensity = defaultDensity == null || defaultDensity.isEmpty() ? "comfortable" : defaultDensity;
    }

    public boolean isDefaultOnlyWithContent() {
        return defaultOnlyWithContent;
    }

    public void setDefaultOnlyWithContent(boolean defaultOnlyWithContent) {
        this.defaultOnlyWithContent = defaultOnlyWithContent;
    }

    public boolean isDefaultShowUnverified() {
        return defaultShowUnverified;
    }

    public void setDefaultShowUnverified(boolean defaultShowUnverified) {
        this.defaultShowUnverified = defaultShowUnverified;
    }
}
