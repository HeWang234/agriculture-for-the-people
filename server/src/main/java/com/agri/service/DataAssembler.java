package com.agri.service;

import com.agri.dto.DataPayload;
import com.agri.entity.ContentItem;
import com.agri.entity.ContentTag;
import com.agri.entity.CropAlias;
import com.agri.entity.CropFieldValue;
import com.agri.entity.CropItem;
import com.agri.entity.CropLinkedSource;
import com.agri.entity.SiteCategory;
import com.agri.entity.SiteConfig;
import com.agri.entity.SiteContentKind;
import com.agri.entity.SiteCropField;
import com.agri.entity.SourceItem;
import com.agri.repository.ContentItemRepository;
import com.agri.repository.ContentTagRepository;
import com.agri.repository.CropAliasRepository;
import com.agri.repository.CropFieldValueRepository;
import com.agri.repository.CropItemRepository;
import com.agri.repository.CropLinkedSourceRepository;
import com.agri.repository.SiteCategoryRepository;
import com.agri.repository.SiteConfigRepository;
import com.agri.repository.SiteContentKindRepository;
import com.agri.repository.SiteCropFieldRepository;
import com.agri.repository.SourceItemRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 把数据库中的实体组装成与原 {@code data/*.json} 完全一致的 JSON 结构。
 *
 * <p>组装时统一按 {@code sort_order} 排序，保证前端渲染顺序与原文件一致。
 * 子表（别名、字段值、标签、关联来源）按父 id 分组，避免 N+1 查询。
 */
@Service
public class DataAssembler {

    private final SiteConfigRepository siteConfigRepository;
    private final SiteCategoryRepository siteCategoryRepository;
    private final SiteContentKindRepository siteContentKindRepository;
    private final SiteCropFieldRepository siteCropFieldRepository;
    private final SourceItemRepository sourceItemRepository;
    private final CropItemRepository cropItemRepository;
    private final CropAliasRepository cropAliasRepository;
    private final CropFieldValueRepository cropFieldValueRepository;
    private final CropLinkedSourceRepository cropLinkedSourceRepository;
    private final ContentItemRepository contentItemRepository;
    private final ContentTagRepository contentTagRepository;

    public DataAssembler(SiteConfigRepository siteConfigRepository,
                         SiteCategoryRepository siteCategoryRepository,
                         SiteContentKindRepository siteContentKindRepository,
                         SiteCropFieldRepository siteCropFieldRepository,
                         SourceItemRepository sourceItemRepository,
                         CropItemRepository cropItemRepository,
                         CropAliasRepository cropAliasRepository,
                         CropFieldValueRepository cropFieldValueRepository,
                         CropLinkedSourceRepository cropLinkedSourceRepository,
                         ContentItemRepository contentItemRepository,
                         ContentTagRepository contentTagRepository) {
        this.siteConfigRepository = siteConfigRepository;
        this.siteCategoryRepository = siteCategoryRepository;
        this.siteContentKindRepository = siteContentKindRepository;
        this.siteCropFieldRepository = siteCropFieldRepository;
        this.sourceItemRepository = sourceItemRepository;
        this.cropItemRepository = cropItemRepository;
        this.cropAliasRepository = cropAliasRepository;
        this.cropFieldValueRepository = cropFieldValueRepository;
        this.cropLinkedSourceRepository = cropLinkedSourceRepository;
        this.contentItemRepository = contentItemRepository;
        this.contentTagRepository = contentTagRepository;
    }

    /** 读取全量数据。只读事务，避免不必要的脏检查。 */
    @Transactional(readOnly = true)
    public DataPayload load() {
        DataPayload payload = new DataPayload();
        payload.setSite(buildSite());
        payload.setSources(buildSources());
        payload.setCrops(buildCrops());
        payload.setContent(buildContent());
        return payload;
    }

    private DataPayload.SiteDto buildSite() {
        DataPayload.SiteDto dto = new DataPayload.SiteDto();

        SiteConfig config = siteConfigRepository.findById(SiteConfig.SINGLETON_ID).orElse(null);
        if (config != null) {
            dto.setTitle(config.getTitle());
            dto.setSubtitle(config.getSubtitle());
            dto.setCheckedDate(config.getCheckedDate());

            DataPayload.DefaultsDto defaults = new DataPayload.DefaultsDto();
            defaults.setTheme(config.getDefaultTheme());
            defaults.setDensity(config.getDefaultDensity());
            defaults.setOnlyWithContent(config.isDefaultOnlyWithContent());
            defaults.setShowUnverified(config.isDefaultShowUnverified());
            dto.setDefaults(defaults);
        }

        List<DataPayload.CategoryDto> categories = new ArrayList<DataPayload.CategoryDto>();
        for (SiteCategory category : siteCategoryRepository.findAllByOrderBySortOrderAsc()) {
            categories.add(new DataPayload.CategoryDto(
                    category.getId(), category.getLabel(), category.getDesc()));
        }
        dto.setCategories(categories);

        List<String> kinds = new ArrayList<String>();
        for (SiteContentKind kind : siteContentKindRepository.findAllByOrderBySortOrderAsc()) {
            kinds.add(kind.getName());
        }
        dto.setContentKinds(kinds);

        List<DataPayload.CropFieldDto> cropFields = new ArrayList<DataPayload.CropFieldDto>();
        for (SiteCropField field : siteCropFieldRepository.findAllByOrderBySortOrderAsc()) {
            cropFields.add(new DataPayload.CropFieldDto(field.getFieldKey(), field.getLabel()));
        }
        dto.setCropFields(cropFields);

        return dto;
    }

    private List<DataPayload.SourceDto> buildSources() {
        List<DataPayload.SourceDto> result = new ArrayList<DataPayload.SourceDto>();
        for (SourceItem item : sourceItemRepository.findAllByOrderBySortOrderAsc()) {
            DataPayload.SourceDto dto = new DataPayload.SourceDto();
            dto.setId(item.getId());
            dto.setName(item.getName());
            dto.setCategory(item.getCategory());
            dto.setOrg(item.getOrg());
            dto.setUrl(item.getUrl());
            dto.setSummary(item.getSummary());
            dto.setLicense(item.getLicense());
            dto.setLicenseUrl(item.getLicenseUrl());
            dto.setReuse(item.getReuse());
            dto.setAvailability(item.getAvailability());
            dto.setNote(item.getNote());
            dto.setChecked(item.getChecked());
            result.add(dto);
        }
        return result;
    }

    private List<DataPayload.CropDto> buildCrops() {
        List<CropItem> crops = cropItemRepository.findAllByOrderBySortOrderAsc();

        /* 一次性取全部子表记录后分组，避免逐作物查询 */
        Map<String, List<CropAlias>> aliasMap = new LinkedHashMap<String, List<CropAlias>>();
        for (CropAlias alias : cropAliasRepository.findAllByOrderByCropIdAscSortOrderAsc()) {
            List<CropAlias> list = aliasMap.get(alias.getCropId());
            if (list == null) {
                list = new ArrayList<CropAlias>();
                aliasMap.put(alias.getCropId(), list);
            }
            list.add(alias);
        }

        Map<String, List<CropFieldValue>> fieldMap = new LinkedHashMap<String, List<CropFieldValue>>();
        for (CropFieldValue value : cropFieldValueRepository.findAllByOrderByCropIdAscSortOrderAsc()) {
            List<CropFieldValue> list = fieldMap.get(value.getCropId());
            if (list == null) {
                list = new ArrayList<CropFieldValue>();
                fieldMap.put(value.getCropId(), list);
            }
            list.add(value);
        }

        Map<String, List<CropLinkedSource>> linkedMap = new LinkedHashMap<String, List<CropLinkedSource>>();
        for (CropLinkedSource linked : cropLinkedSourceRepository.findAllByOrderByCropIdAscSortOrderAsc()) {
            List<CropLinkedSource> list = linkedMap.get(linked.getCropId());
            if (list == null) {
                list = new ArrayList<CropLinkedSource>();
                linkedMap.put(linked.getCropId(), list);
            }
            list.add(linked);
        }

        List<DataPayload.CropDto> result = new ArrayList<DataPayload.CropDto>();
        for (CropItem crop : crops) {
            DataPayload.CropDto dto = new DataPayload.CropDto();
            dto.setId(crop.getId());
            dto.setName(crop.getName());
            dto.setStatus(crop.getStatus());
            dto.setNote(crop.getNote());

            List<String> aliases = new ArrayList<String>();
            List<CropAlias> aliasList = aliasMap.get(crop.getId());
            if (aliasList != null) {
                for (CropAlias alias : aliasList) {
                    aliases.add(alias.getAlias());
                }
            }
            dto.setAliases(aliases);

            Map<String, String> fields = new LinkedHashMap<String, String>();
            Map<String, String> evidence = new LinkedHashMap<String, String>();
            List<CropFieldValue> fieldList = fieldMap.get(crop.getId());
            if (fieldList != null) {
                for (CropFieldValue value : fieldList) {
                    fields.put(value.getFieldKey(), value.getFieldValue());
                    evidence.put(value.getFieldKey(), value.getEvidence());
                }
            }
            dto.setFields(fields);
            dto.setEvidence(evidence);

            List<String> linkedSources = new ArrayList<String>();
            List<CropLinkedSource> linkedList = linkedMap.get(crop.getId());
            if (linkedList != null) {
                for (CropLinkedSource linked : linkedList) {
                    linkedSources.add(linked.getSourceId());
                }
            }
            dto.setLinkedSources(linkedSources);

            result.add(dto);
        }
        return result;
    }

    private List<DataPayload.ContentDto> buildContent() {
        Map<String, List<ContentTag>> tagMap = new LinkedHashMap<String, List<ContentTag>>();
        for (ContentTag tag : contentTagRepository.findAllByOrderByContentIdAscSortOrderAsc()) {
            List<ContentTag> list = tagMap.get(tag.getContentId());
            if (list == null) {
                list = new ArrayList<ContentTag>();
                tagMap.put(tag.getContentId(), list);
            }
            list.add(tag);
        }

        List<DataPayload.ContentDto> result = new ArrayList<DataPayload.ContentDto>();
        for (ContentItem item : contentItemRepository.findAllByOrderBySortOrderAsc()) {
            DataPayload.ContentDto dto = new DataPayload.ContentDto();
            dto.setId(item.getId());
            dto.setTitle(item.getTitle());
            dto.setKind(item.getKind());
            dto.setSourceId(item.getSourceId());
            dto.setOrigin(item.getOrigin());
            dto.setAttribution(item.getAttribution());
            dto.setBody(item.getBody());
            dto.setUpdated(item.getUpdated());

            List<String> tags = new ArrayList<String>();
            List<ContentTag> tagList = tagMap.get(item.getId());
            if (tagList != null) {
                for (ContentTag tag : tagList) {
                    tags.add(tag.getTag());
                }
            }
            dto.setTags(tags);

            result.add(dto);
        }
        return result;
    }
}
