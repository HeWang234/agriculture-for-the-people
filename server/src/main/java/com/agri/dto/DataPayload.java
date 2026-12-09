package com.agri.dto;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * {@code GET /api/data} 的响应结构，必须与原 {@code data/*.json} 完全一致。
 *
 * <p>字段顺序按原 JSON 声明顺序输出（Jackson 默认按 getter/字段声明顺序，
 * 这里用 {@code @JsonPropertyOrder} 显式固定），前端 {@code app.js} 与
 * {@code admin.js} 都依赖这套结构。
 */
public class DataPayload {

    private SiteDto site = new SiteDto();
    private List<SourceDto> sources = new ArrayList<SourceDto>();
    private List<CropDto> crops = new ArrayList<CropDto>();
    private List<ContentDto> content = new ArrayList<ContentDto>();

    public SiteDto getSite() {
        return site;
    }

    public void setSite(SiteDto site) {
        this.site = site;
    }

    public List<SourceDto> getSources() {
        return sources;
    }

    public void setSources(List<SourceDto> sources) {
        this.sources = sources;
    }

    public List<CropDto> getCrops() {
        return crops;
    }

    public void setCrops(List<CropDto> crops) {
        this.crops = crops;
    }

    public List<ContentDto> getContent() {
        return content;
    }

    public void setContent(List<ContentDto> content) {
        this.content = content;
    }

    /* ---------------- site ---------------- */

    public static class SiteDto {
        private String title = "";
        private String subtitle = "";
        private List<CategoryDto> categories = new ArrayList<CategoryDto>();
        private List<String> contentKinds = new ArrayList<String>();
        private List<CropFieldDto> cropFields = new ArrayList<CropFieldDto>();
        private DefaultsDto defaults = new DefaultsDto();
        private String checkedDate = "";

        public String getTitle() {
            return title;
        }

        public void setTitle(String title) {
            this.title = title;
        }

        public String getSubtitle() {
            return subtitle;
        }

        public void setSubtitle(String subtitle) {
            this.subtitle = subtitle;
        }

        public List<CategoryDto> getCategories() {
            return categories;
        }

        public void setCategories(List<CategoryDto> categories) {
            this.categories = categories;
        }

        public List<String> getContentKinds() {
            return contentKinds;
        }

        public void setContentKinds(List<String> contentKinds) {
            this.contentKinds = contentKinds;
        }

        public List<CropFieldDto> getCropFields() {
            return cropFields;
        }

        public void setCropFields(List<CropFieldDto> cropFields) {
            this.cropFields = cropFields;
        }

        public DefaultsDto getDefaults() {
            return defaults;
        }

        public void setDefaults(DefaultsDto defaults) {
            this.defaults = defaults;
        }

        public String getCheckedDate() {
            return checkedDate;
        }

        public void setCheckedDate(String checkedDate) {
            this.checkedDate = checkedDate;
        }
    }

    public static class CategoryDto {
        private String id = "";
        private String label = "";
        private String desc = "";

        public CategoryDto() {
        }

        public CategoryDto(String id, String label, String desc) {
            this.id = id;
            this.label = label;
            this.desc = desc;
        }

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
            this.label = label;
        }

        public String getDesc() {
            return desc;
        }

        public void setDesc(String desc) {
            this.desc = desc;
        }
    }

    public static class CropFieldDto {
        private String key = "";
        private String label = "";

        public CropFieldDto() {
        }

        public CropFieldDto(String key, String label) {
            this.key = key;
            this.label = label;
        }

        public String getKey() {
            return key;
        }

        public void setKey(String key) {
            this.key = key;
        }

        public String getLabel() {
            return label;
        }

        public void setLabel(String label) {
            this.label = label;
        }
    }

    public static class DefaultsDto {
        private String theme = "light";
        private String density = "comfortable";
        private boolean onlyWithContent = false;
        private boolean showUnverified = true;

        public String getTheme() {
            return theme;
        }

        public void setTheme(String theme) {
            this.theme = theme;
        }

        public String getDensity() {
            return density;
        }

        public void setDensity(String density) {
            this.density = density;
        }

        public boolean isOnlyWithContent() {
            return onlyWithContent;
        }

        public void setOnlyWithContent(boolean onlyWithContent) {
            this.onlyWithContent = onlyWithContent;
        }

        public boolean isShowUnverified() {
            return showUnverified;
        }

        public void setShowUnverified(boolean showUnverified) {
            this.showUnverified = showUnverified;
        }
    }

    /* ---------------- sources ---------------- */

    public static class SourceDto {
        private String id = "";
        private String name = "";
        private String category = "";
        private String org = "";
        private String url = "";
        private String summary = "";
        private String license = "";
        private String licenseUrl = "";
        private String reuse = "";
        private String availability = "";
        private String note = "";
        private String checked = "";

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
            this.name = name;
        }

        public String getCategory() {
            return category;
        }

        public void setCategory(String category) {
            this.category = category;
        }

        public String getOrg() {
            return org;
        }

        public void setOrg(String org) {
            this.org = org;
        }

        public String getUrl() {
            return url;
        }

        public void setUrl(String url) {
            this.url = url;
        }

        public String getSummary() {
            return summary;
        }

        public void setSummary(String summary) {
            this.summary = summary;
        }

        public String getLicense() {
            return license;
        }

        public void setLicense(String license) {
            this.license = license;
        }

        public String getLicenseUrl() {
            return licenseUrl;
        }

        public void setLicenseUrl(String licenseUrl) {
            this.licenseUrl = licenseUrl;
        }

        public String getReuse() {
            return reuse;
        }

        public void setReuse(String reuse) {
            this.reuse = reuse;
        }

        public String getAvailability() {
            return availability;
        }

        public void setAvailability(String availability) {
            this.availability = availability;
        }

        public String getNote() {
            return note;
        }

        public void setNote(String note) {
            this.note = note;
        }

        public String getChecked() {
            return checked;
        }

        public void setChecked(String checked) {
            this.checked = checked;
        }
    }

    /* ---------------- crops ---------------- */

    public static class CropDto {
        private String id = "";
        private String name = "";
        private List<String> aliases = new ArrayList<String>();
        private String status = "";
        /** 用 LinkedHashMap 保留字段键顺序。 */
        private Map<String, String> fields = new LinkedHashMap<String, String>();
        private Map<String, String> evidence = new LinkedHashMap<String, String>();
        private List<String> linkedSources = new ArrayList<String>();
        private String note = "";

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
            this.name = name;
        }

        public List<String> getAliases() {
            return aliases;
        }

        public void setAliases(List<String> aliases) {
            this.aliases = aliases;
        }

        public String getStatus() {
            return status;
        }

        public void setStatus(String status) {
            this.status = status;
        }

        public Map<String, String> getFields() {
            return fields;
        }

        public void setFields(Map<String, String> fields) {
            this.fields = fields;
        }

        public Map<String, String> getEvidence() {
            return evidence;
        }

        public void setEvidence(Map<String, String> evidence) {
            this.evidence = evidence;
        }

        public List<String> getLinkedSources() {
            return linkedSources;
        }

        public void setLinkedSources(List<String> linkedSources) {
            this.linkedSources = linkedSources;
        }

        public String getNote() {
            return note;
        }

        public void setNote(String note) {
            this.note = note;
        }
    }

    /* ---------------- content ---------------- */

    /**
     * 内容条目。
     *
     * <p>键顺序固定为 {@code id, title, kind, sourceId, origin, attribution, body, tags, updated}。
     * 原 {@code content.json} 的键顺序本身不统一（前 24 条以 {@code updated} 开头，
     * 后 2 条以 {@code tags} 开头），无法逐条复现；统一顺序不影响任何前端逻辑
     * （JS 按键名取值，不依赖顺序）。
     */
    @com.fasterxml.jackson.annotation.JsonPropertyOrder({
            "id", "title", "kind", "sourceId", "origin", "attribution", "body", "tags", "updated"})
    public static class ContentDto {
        private String id = "";
        private String title = "";
        private String kind = "";
        private String sourceId = "";
        private String origin = "";
        private String attribution = "";
        private String body = "";
        private List<String> tags = new ArrayList<String>();
        private String updated = "";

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

        public List<String> getTags() {
            return tags;
        }

        public void setTags(List<String> tags) {
            this.tags = tags;
        }

        public String getUpdated() {
            return updated;
        }

        public void setUpdated(String updated) {
            this.updated = updated;
        }
    }
}
