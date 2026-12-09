package com.agri.service;

import com.agri.dto.ContentRequest;
import com.agri.dto.DataPayload;
import com.agri.entity.ContentItem;
import com.agri.entity.ContentTag;
import com.agri.entity.CropFieldValue;
import com.agri.entity.CropItem;
import com.agri.entity.SiteCategory;
import com.agri.entity.SiteConfig;
import com.agri.entity.SiteContentKind;
import com.agri.entity.SiteCropField;
import com.agri.repository.ContentItemRepository;
import com.agri.repository.ContentTagRepository;
import com.agri.repository.CropFieldValueRepository;
import com.agri.repository.CropItemRepository;
import com.agri.repository.SiteCategoryRepository;
import com.agri.repository.SiteConfigRepository;
import com.agri.repository.SiteContentKindRepository;
import com.agri.repository.SiteCropFieldRepository;
import com.agri.repository.SourceItemRepository;
import com.agri.web.ApiException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * 写操作服务：站点配置、内容条目、作物字段。
 *
 * <p>写入策略与原 Node 版的 {@code commit()} 一致：
 * 先在内存中构造「写入后的完整数据」，跑一遍全量校验，通过后才落库。
 * 这样能拦截跨集合的引用错误（例如新增内容引用了不存在的来源）。
 *
 * <p>落库方式：{@code save()} 会按主键覆盖，因此对子表（标签、分类等）
 * 采用「先删后插」，保证顺序与内容完全跟随请求。
 */
@Service
public class DataMutationService {

    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("yyyy-MM-dd");

    private final DataAssembler assembler;
    private final DataValidator validator;
    private final SiteConfigRepository siteConfigRepository;
    private final SiteCategoryRepository siteCategoryRepository;
    private final SiteContentKindRepository siteContentKindRepository;
    private final SiteCropFieldRepository siteCropFieldRepository;
    private final SourceItemRepository sourceItemRepository;
    private final ContentItemRepository contentItemRepository;
    private final ContentTagRepository contentTagRepository;
    private final CropItemRepository cropItemRepository;
    private final CropFieldValueRepository cropFieldValueRepository;

    public DataMutationService(DataAssembler assembler,
                               DataValidator validator,
                               SiteConfigRepository siteConfigRepository,
                               SiteCategoryRepository siteCategoryRepository,
                               SiteContentKindRepository siteContentKindRepository,
                               SiteCropFieldRepository siteCropFieldRepository,
                               SourceItemRepository sourceItemRepository,
                               ContentItemRepository contentItemRepository,
                               ContentTagRepository contentTagRepository,
                               CropItemRepository cropItemRepository,
                               CropFieldValueRepository cropFieldValueRepository) {
        this.assembler = assembler;
        this.validator = validator;
        this.siteConfigRepository = siteConfigRepository;
        this.siteCategoryRepository = siteCategoryRepository;
        this.siteContentKindRepository = siteContentKindRepository;
        this.siteCropFieldRepository = siteCropFieldRepository;
        this.sourceItemRepository = sourceItemRepository;
        this.contentItemRepository = contentItemRepository;
        this.contentTagRepository = contentTagRepository;
        this.cropItemRepository = cropItemRepository;
        this.cropFieldValueRepository = cropFieldValueRepository;
    }

    /* ---------------- 站点配置 ---------------- */

    /**
     * 整体替换站点配置。
     *
     * <p>原 Node 版直接用请求体覆盖 {@code site.json}，因此这里也做整体替换：
     * 标量字段写入单行表，三个数组先清空再按请求顺序插入。
     */
    @Transactional
    public DataPayload.SiteDto replaceSite(DataPayload.SiteDto incoming) {
        DataPayload current = assembler.load();

        DataPayload candidate = new DataPayload();
        candidate.setSite(incoming);
        candidate.setSources(current.getSources());
        candidate.setCrops(current.getCrops());
        candidate.setContent(current.getContent());

        List<String> errors = validator.validate(candidate);
        if (!errors.isEmpty()) {
            throw ApiException.validationFailedJoined(errors);
        }

        SiteConfig config = siteConfigRepository.findById(SiteConfig.SINGLETON_ID)
                .orElseGet(SiteConfig::new);
        config.setId(SiteConfig.SINGLETON_ID);
        config.setTitle(incoming.getTitle());
        config.setSubtitle(incoming.getSubtitle());
        config.setCheckedDate(incoming.getCheckedDate());
        if (incoming.getDefaults() != null) {
            config.setDefaultTheme(incoming.getDefaults().getTheme());
            config.setDefaultDensity(incoming.getDefaults().getDensity());
            config.setDefaultOnlyWithContent(incoming.getDefaults().isOnlyWithContent());
            config.setDefaultShowUnverified(incoming.getDefaults().isShowUnverified());
        }
        siteConfigRepository.save(config);

        siteCategoryRepository.deleteAll();
        siteCategoryRepository.flush();
        int order = 0;
        for (DataPayload.CategoryDto dto : incoming.getCategories()) {
            SiteCategory category = new SiteCategory();
            category.setId(dto.getId());
            category.setLabel(dto.getLabel());
            category.setDesc(dto.getDesc());
            category.setSortOrder(order++);
            siteCategoryRepository.save(category);
        }

        siteContentKindRepository.deleteAll();
        siteContentKindRepository.flush();
        order = 0;
        for (String name : incoming.getContentKinds()) {
            SiteContentKind kind = new SiteContentKind();
            kind.setName(name);
            kind.setSortOrder(order++);
            siteContentKindRepository.save(kind);
        }

        /*
         * 必须先 flush 删除语句再插入：site_crop_field.field_key 上有唯一约束，
         * 而 Hibernate 的批处理会把 INSERT 排到 DELETE 之前执行，导致唯一约束冲突
         * （实测报 UK_8EDYB5YF9DB3KJFA3GTUWYHKY_INDEX_C 冲突）。
         * deleteAll() 后立即 flush() 可强制 DELETE 先落库。
         */
        siteCropFieldRepository.deleteAll();
        siteCropFieldRepository.flush();
        order = 0;
        for (DataPayload.CropFieldDto dto : incoming.getCropFields()) {
            SiteCropField field = new SiteCropField();
            field.setFieldKey(dto.getKey());
            field.setLabel(dto.getLabel());
            field.setSortOrder(order++);
            siteCropFieldRepository.save(field);
        }
        siteCropFieldRepository.flush();

        return assembler.load().getSite();
    }

    /* ---------------- 内容条目 ---------------- */

    /**
     * 新增内容。
     *
     * <p>与原 Node 版一致：id 缺失返回 400，id 重复返回 409，
     * 未提供的字段用默认值补齐，{@code updated} 缺省为当天。
     */
    @Transactional
    public DataPayload.ContentDto createContent(ContentRequest incoming) {
        if (incoming == null || isBlank(incoming.getId())) {
            throw ApiException.badRequest("缺少 id");
        }
        if (contentItemRepository.existsById(incoming.getId())) {
            throw ApiException.conflict("id 已存在：" + incoming.getId());
        }

        DataPayload.ContentDto item = new DataPayload.ContentDto();
        item.setId(incoming.getId());
        item.setTitle(nullToEmpty(incoming.getTitle()));
        item.setKind(isBlank(incoming.getKind()) ? "其他" : incoming.getKind());
        item.setSourceId(nullToEmpty(incoming.getSourceId()));
        item.setOrigin(isBlank(incoming.getOrigin()) ? "source" : incoming.getOrigin());
        item.setBody(nullToEmpty(incoming.getBody()));
        item.setAttribution(nullToEmpty(incoming.getAttribution()));
        item.setTags(incoming.getTags() == null ? new ArrayList<String>() : incoming.getTags());
        item.setUpdated(isBlank(incoming.getUpdated()) ? today() : incoming.getUpdated());

        DataPayload candidate = withContentReplaced(item, false);
        List<String> errors = validator.validate(candidate);
        if (!errors.isEmpty()) {
            throw ApiException.validationFailedJoined(errors);
        }

        int nextOrder = contentItemRepository.findAllByOrderBySortOrderAsc().size();
        persistContent(item, nextOrder);
        return item;
    }

    /**
     * 更新内容。
     *
     * <p>与原 Node 版 {@code Object.assign({}, list[index], body)} 一致：
     * 请求体中<b>未提供</b>的字段保持原值，<b>显式提供</b>（含空串）的字段覆盖原值；
     * {@code id} 强制保持为路径中的 id。
     *
     * <p>请求体用 {@link ContentRequest}（字段默认 null）而非输出 DTO，
     * 否则无法区分「未提供」与「显式清空」。
     */
    @Transactional
    public DataPayload.ContentDto updateContent(String id, ContentRequest incoming) {
        ContentItem existing = contentItemRepository.findById(id)
                .orElseThrow(() -> ApiException.notFound("内容不存在：" + id));
        if (incoming == null) {
            incoming = new ContentRequest();
        }

        DataPayload.ContentDto item = new DataPayload.ContentDto();
        item.setId(id);
        item.setTitle(incoming.getTitle() != null ? incoming.getTitle() : existing.getTitle());
        item.setKind(incoming.getKind() != null ? incoming.getKind() : existing.getKind());
        item.setSourceId(incoming.getSourceId() != null ? incoming.getSourceId() : existing.getSourceId());
        item.setOrigin(incoming.getOrigin() != null ? incoming.getOrigin() : existing.getOrigin());
        item.setBody(incoming.getBody() != null ? incoming.getBody() : existing.getBody());
        item.setAttribution(incoming.getAttribution() != null
                ? incoming.getAttribution() : existing.getAttribution());
        item.setUpdated(isBlank(incoming.getUpdated()) ? today() : incoming.getUpdated());

        if (incoming.getTags() != null) {
            item.setTags(incoming.getTags());
        } else {
            List<String> tags = new ArrayList<String>();
            for (ContentTag tag : contentTagRepository.findByContentIdOrderBySortOrderAsc(id)) {
                tags.add(tag.getTag());
            }
            item.setTags(tags);
        }

        DataPayload candidate = withContentReplaced(item, true);
        List<String> errors = validator.validate(candidate);
        if (!errors.isEmpty()) {
            throw ApiException.validationFailedJoined(errors);
        }

        persistContent(item, existing.getSortOrder());
        return item;
    }

    /** 删除内容。 */
    @Transactional
    public void deleteContent(String id) {
        if (!contentItemRepository.existsById(id)) {
            throw ApiException.notFound("内容不存在：" + id);
        }
        contentTagRepository.deleteByContentId(id);
        contentItemRepository.deleteById(id);
    }

    private void persistContent(DataPayload.ContentDto item, int sortOrder) {
        ContentItem entity = contentItemRepository.findById(item.getId()).orElseGet(ContentItem::new);
        entity.setId(item.getId());
        entity.setTitle(item.getTitle());
        entity.setKind(item.getKind());
        entity.setSourceId(item.getSourceId());
        entity.setOrigin(item.getOrigin());
        entity.setAttribution(item.getAttribution());
        entity.setBody(item.getBody());
        entity.setUpdated(item.getUpdated());
        entity.setSortOrder(sortOrder);
        contentItemRepository.save(entity);
        contentItemRepository.flush();

        /* 先 flush 删除语句，避免与后续 INSERT 交错（与 replaceSite 同理） */
        contentTagRepository.deleteByContentId(item.getId());
        contentTagRepository.flush();
        int order = 0;
        for (String tag : item.getTags()) {
            ContentTag entityTag = new ContentTag();
            entityTag.setContentId(item.getId());
            entityTag.setTag(tag);
            entityTag.setSortOrder(order++);
            contentTagRepository.save(entityTag);
        }
        contentTagRepository.flush();
    }

    /** 构造「替换掉某条内容后」的完整数据快照，供校验使用。 */
    private DataPayload withContentReplaced(DataPayload.ContentDto item, boolean replaceExisting) {
        DataPayload current = assembler.load();
        List<DataPayload.ContentDto> list = new ArrayList<DataPayload.ContentDto>();
        boolean found = false;
        for (DataPayload.ContentDto existing : current.getContent()) {
            if (existing.getId().equals(item.getId())) {
                if (replaceExisting) {
                    list.add(item);
                }
                found = true;
            } else {
                list.add(existing);
            }
        }
        if (!found) {
            list.add(item);
        }
        current.setContent(list);
        return current;
    }

    /* ---------------- 作物字段 ---------------- */

    /**
     * 更新作物的单个字段值与依据。
     *
     * <p>与原 Node 版一致：{@code value} 与 {@code evidence} 都强制转为字符串（null → 空串）。
     * 请求体只有这两个键，因此不做合并——字段值与依据同时被覆盖。
     */
    @Transactional
    public DataPayload.CropDto updateCropField(String cropId, String fieldKey,
                                               String value, String evidence) {
        CropItem crop = cropItemRepository.findById(cropId)
                .orElseThrow(() -> ApiException.notFound("作物不存在：" + cropId));

        CropFieldValue fieldValue = cropFieldValueRepository
                .findByCropIdAndFieldKey(cropId, fieldKey)
                .orElseGet(() -> {
                    CropFieldValue created = new CropFieldValue();
                    created.setCropId(cropId);
                    created.setFieldKey(fieldKey);
                    created.setSortOrder(nextFieldOrder(cropId));
                    return created;
                });
        fieldValue.setFieldValue(value == null ? "" : value);
        fieldValue.setEvidence(evidence == null ? "" : evidence);
        cropFieldValueRepository.save(fieldValue);

        /* 作物存在但字段键未定义时，校验会报「未知字段」，与原版行为一致 */
        DataPayload payload = assembler.load();
        List<String> errors = validator.validate(payload);
        if (!errors.isEmpty()) {
            throw ApiException.validationFailedJoined(errors);
        }

        for (DataPayload.CropDto dto : payload.getCrops()) {
            if (dto.getId().equals(crop.getId())) {
                return dto;
            }
        }
        throw ApiException.notFound("作物不存在：" + cropId);
    }

    private int nextFieldOrder(String cropId) {
        List<CropFieldValue> existing = cropFieldValueRepository.findByCropIdOrderBySortOrderAsc(cropId);
        int max = -1;
        for (CropFieldValue value : existing) {
            max = Math.max(max, value.getSortOrder());
        }
        return max + 1;
    }

    /* ---------------- 工具 ---------------- */

    public static String today() {
        return LocalDate.now().format(DATE);
    }

    private static boolean isBlank(String value) {
        return value == null || value.isEmpty();
    }

    private static String nullToEmpty(String value) {
        return value == null ? "" : value;
    }

    /** 供校验层复用：当前数据的字段键白名单。 */
    @Transactional(readOnly = true)
    public Map<String, String> cropFieldLabels() {
        java.util.Map<String, String> result = new java.util.LinkedHashMap<String, String>();
        for (SiteCropField field : siteCropFieldRepository.findAllByOrderBySortOrderAsc()) {
            result.put(field.getFieldKey(), field.getLabel());
        }
        return result;
    }

    /** 来源是否存在（供删除来源等扩展操作使用）。 */
    @Transactional(readOnly = true)
    public boolean sourceExists(String id) {
        return sourceItemRepository.existsById(id);
    }
}
