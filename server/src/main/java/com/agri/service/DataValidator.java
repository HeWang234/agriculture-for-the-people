package com.agri.service;

import com.agri.dto.DataPayload;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 数据校验：逐条移植原 {@code server/core.js} 的 {@code validate()}。
 *
 * <p>规则完全对齐，包括错误文案格式（前端会把 {@code details} 直接展示给用户）：
 * <ul>
 *   <li>site.title 必填；site.categories 不可为空</li>
 *   <li>sources：id 唯一、name 必填、category 必须存在于 site.categories、
 *       url 必须是 http(s)、licenseUrl 若非空必须是 http(s)、reuse 与 availability 必须在枚举内</li>
 *   <li>content：id 唯一、title 必填、body 必须是字符串、sourceId 若非空必须存在于 sources</li>
 *   <li>crops：id 唯一、fields 必须存在且所有键都在 site.cropFields 内</li>
 * </ul>
 *
 * <p>注意：原实现用 {@code typeof c.body !== 'string'} 判断，JSON 里 {@code null} 会被判为非法；
 * 这里保持一致（null 视为非字符串）。
 */
@Component
public class DataValidator {

    private static final List<String> REUSE = Arrays.asList("open", "conditional", "restricted", "unknown");
    private static final List<String> AVAILABILITY = Arrays.asList("online", "archived", "unknown");

    /**
     * @return 错误列表；为空表示校验通过
     */
    public List<String> validate(DataPayload data) {
        List<String> errors = new ArrayList<String>();
        if (data == null) {
            errors.add("数据为空");
            return errors;
        }

        DataPayload.SiteDto site = data.getSite();
        if (site == null) {
            site = new DataPayload.SiteDto();
        }

        Set<String> categories = new HashSet<String>();
        List<DataPayload.CategoryDto> categoryList = site.getCategories();
        if (categoryList != null) {
            for (DataPayload.CategoryDto category : categoryList) {
                if (category != null && category.getId() != null) {
                    categories.add(category.getId());
                }
            }
        }

        Set<String> fieldKeys = new HashSet<String>();
        List<DataPayload.CropFieldDto> cropFieldList = site.getCropFields();
        if (cropFieldList != null) {
            for (DataPayload.CropFieldDto field : cropFieldList) {
                if (field != null && field.getKey() != null) {
                    fieldKeys.add(field.getKey());
                }
            }
        }

        if (isBlank(site.getTitle())) {
            errors.add("site.title 缺失");
        }
        if (categoryList == null || categoryList.isEmpty()) {
            errors.add("site.categories 为空");
        }

        /* ---- sources ---- */
        Set<String> sourceIds = new LinkedHashSet<String>();
        List<DataPayload.SourceDto> sources = data.getSources();
        if (sources != null) {
            for (int i = 0; i < sources.size(); i++) {
                DataPayload.SourceDto source = sources.get(i);
                if (source == null) {
                    errors.add("sources[" + i + "] 为空");
                    continue;
                }
                if (isBlank(source.getId())) {
                    errors.add("sources[" + i + "] 缺少 id");
                } else if (sourceIds.contains(source.getId())) {
                    errors.add("sources id 重复：" + source.getId());
                } else {
                    sourceIds.add(source.getId());
                }
                if (isBlank(source.getName())) {
                    errors.add("sources[" + i + "] 缺少 name");
                }
                if (!categories.contains(source.getCategory())) {
                    errors.add("sources[" + i + "] 分类无效：" + source.getCategory());
                }
                if (!isHttpUrl(source.getUrl())) {
                    errors.add("sources[" + i + "] url 无效");
                }
                if (!isBlank(source.getLicenseUrl()) && !isHttpUrl(source.getLicenseUrl())) {
                    errors.add("sources[" + i + "] licenseUrl 无效");
                }
                if (!REUSE.contains(source.getReuse())) {
                    errors.add("sources[" + i + "] reuse 无效");
                }
                if (!AVAILABILITY.contains(source.getAvailability())) {
                    errors.add("sources[" + i + "] availability 无效");
                }
            }
        }

        /* ---- content ---- */
        Set<String> contentIds = new LinkedHashSet<String>();
        List<DataPayload.ContentDto> contentList = data.getContent();
        if (contentList != null) {
            for (int i = 0; i < contentList.size(); i++) {
                DataPayload.ContentDto item = contentList.get(i);
                if (item == null) {
                    errors.add("content[" + i + "] 为空");
                    continue;
                }
                if (isBlank(item.getId())) {
                    errors.add("content[" + i + "] 缺少 id");
                } else if (contentIds.contains(item.getId())) {
                    errors.add("content id 重复：" + item.getId());
                } else {
                    contentIds.add(item.getId());
                }
                if (isBlank(item.getTitle())) {
                    errors.add("content[" + i + "] 缺少 title");
                }
                if (item.getBody() == null) {
                    errors.add("content[" + i + "] body 必须为字符串");
                }
                if (!isBlank(item.getSourceId()) && !sourceIds.contains(item.getSourceId())) {
                    errors.add("content[" + i + "] 引用了不存在的来源：" + item.getSourceId());
                }
            }
        }

        /* ---- crops ---- */
        Set<String> cropIds = new LinkedHashSet<String>();
        List<DataPayload.CropDto> crops = data.getCrops();
        if (crops != null) {
            for (int i = 0; i < crops.size(); i++) {
                DataPayload.CropDto crop = crops.get(i);
                if (crop == null) {
                    errors.add("crops[" + i + "] 为空");
                    continue;
                }
                if (isBlank(crop.getId())) {
                    errors.add("crops[" + i + "] 缺少 id");
                } else if (cropIds.contains(crop.getId())) {
                    errors.add("crops id 重复：" + crop.getId());
                } else {
                    cropIds.add(crop.getId());
                }

                Map<String, String> fields = crop.getFields();
                if (fields == null) {
                    errors.add("crops[" + i + "] 缺少 fields");
                } else {
                    for (String key : fields.keySet()) {
                        if (!fieldKeys.contains(key)) {
                            errors.add("crops[" + i + "] 未知字段：" + key);
                        }
                    }
                }
            }
        }

        return errors;
    }

    private static boolean isBlank(String value) {
        return value == null || value.isEmpty();
    }

    /** 与原 {@code isHttpUrl} 一致：必须以 http:// 或 https:// 开头。 */
    private static boolean isHttpUrl(String value) {
        return value != null && (value.startsWith("http://") || value.startsWith("https://"));
    }
}
