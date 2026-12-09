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
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.List;
import java.util.Map;

/**
 * 种子数据导入：库为空时把 {@code data/*.json} 灌入数据库。
 *
 * <p>只在 {@code site_config} 表不存在任何行时执行，避免覆盖用户已编辑的数据。
 * 导入后会跑一遍全量校验，校验失败则抛异常终止启动——宁可启动失败，
 * 也不要带着不合法数据对外服务。
 *
 * <p>可用 {@code -Dagri.skip-seed=true} 跳过导入。
 *
 * <p><b>顺序要求</b>：必须早于 {@link BuildCommand}（{@code @Order(100)}）执行。
 * {@code ApplicationRunner} 未标注 {@code @Order} 时默认是
 * {@code Ordered.LOWEST_PRECEDENCE}，会被排到 {@code BuildCommand} 之后——
 * 那样 {@code --validate} / {@code --build} 读到的就是空库，校验必然失败。
 * 因此这里显式声明 {@code @Order(50)}。
 */
@Component
@Order(50)
public class SeedService implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(SeedService.class);

    private final ObjectMapper objectMapper;
    private final DataValidator validator;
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

    public SeedService(ObjectMapper objectMapper,
                       DataValidator validator,
                       SiteConfigRepository siteConfigRepository,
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
        this.objectMapper = objectMapper;
        this.validator = validator;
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

    @Override
    public void run(ApplicationArguments args) {
        if (Boolean.parseBoolean(System.getProperty("agri.skip-seed", "false"))) {
            log.info("[seed] 已按 -Dagri.skip-seed=true 跳过导入");
            return;
        }
        if (siteConfigRepository.count() > 0) {
            log.info("[seed] 数据库已有数据，跳过导入（来源 {} 条，内容 {} 条，作物 {} 个）",
                    sourceItemRepository.count(), contentItemRepository.count(), cropItemRepository.count());
            return;
        }
        Path dataDir = Paths.get(System.getProperty("agri.root", ".")).resolve("data");
        if (!Files.isDirectory(dataDir)) {
            log.warn("[seed] 未找到 data/ 目录（{}），跳过导入", dataDir);
            return;
        }
        try {
            DataPayload payload = readJson(dataDir);
            List<String> errors = validator.validate(payload);
            if (!errors.isEmpty()) {
                throw new IllegalStateException("种子数据校验失败：\n - " + String.join("\n - ", errors));
            }
            persist(payload);
            log.info("[seed] 已从 data/*.json 导入：来源 {} 条，内容 {} 条，作物 {} 个",
                    payload.getSources().size(), payload.getContent().size(), payload.getCrops().size());
        } catch (Exception e) {
            throw new IllegalStateException("[seed] 导入失败：" + e.getMessage(), e);
        }
    }

    private DataPayload readJson(Path dataDir) throws Exception {
        DataPayload payload = new DataPayload();
        payload.setSite(objectMapper.readValue(
                Files.readAllBytes(dataDir.resolve("site.json")), DataPayload.SiteDto.class));
        payload.setSources(objectMapper.readValue(
                Files.readAllBytes(dataDir.resolve("sources.json")),
                objectMapper.getTypeFactory().constructCollectionType(
                        java.util.List.class, DataPayload.SourceDto.class)));
        payload.setCrops(objectMapper.readValue(
                Files.readAllBytes(dataDir.resolve("crops.json")),
                objectMapper.getTypeFactory().constructCollectionType(
                        java.util.List.class, DataPayload.CropDto.class)));
        payload.setContent(objectMapper.readValue(
                Files.readAllBytes(dataDir.resolve("content.json")),
                objectMapper.getTypeFactory().constructCollectionType(
                        java.util.List.class, DataPayload.ContentDto.class)));
        return payload;
    }

    @Transactional
    public void persist(DataPayload payload) {
        DataPayload.SiteDto site = payload.getSite();

        SiteConfig config = new SiteConfig();
        config.setId(SiteConfig.SINGLETON_ID);
        config.setTitle(site.getTitle());
        config.setSubtitle(site.getSubtitle());
        config.setCheckedDate(site.getCheckedDate());
        if (site.getDefaults() != null) {
            config.setDefaultTheme(site.getDefaults().getTheme());
            config.setDefaultDensity(site.getDefaults().getDensity());
            config.setDefaultOnlyWithContent(site.getDefaults().isOnlyWithContent());
            config.setDefaultShowUnverified(site.getDefaults().isShowUnverified());
        }
        siteConfigRepository.save(config);

        int order = 0;
        for (DataPayload.CategoryDto dto : site.getCategories()) {
            SiteCategory category = new SiteCategory();
            category.setId(dto.getId());
            category.setLabel(dto.getLabel());
            category.setDesc(dto.getDesc());
            category.setSortOrder(order++);
            siteCategoryRepository.save(category);
        }

        order = 0;
        for (String name : site.getContentKinds()) {
            SiteContentKind kind = new SiteContentKind();
            kind.setName(name);
            kind.setSortOrder(order++);
            siteContentKindRepository.save(kind);
        }

        order = 0;
        for (DataPayload.CropFieldDto dto : site.getCropFields()) {
            SiteCropField field = new SiteCropField();
            field.setFieldKey(dto.getKey());
            field.setLabel(dto.getLabel());
            field.setSortOrder(order++);
            siteCropFieldRepository.save(field);
        }

        order = 0;
        for (DataPayload.SourceDto dto : payload.getSources()) {
            SourceItem item = new SourceItem();
            item.setId(dto.getId());
            item.setName(dto.getName());
            item.setCategory(dto.getCategory());
            item.setOrg(dto.getOrg());
            item.setUrl(dto.getUrl());
            item.setSummary(dto.getSummary());
            item.setLicense(dto.getLicense());
            item.setLicenseUrl(dto.getLicenseUrl());
            item.setReuse(dto.getReuse());
            item.setAvailability(dto.getAvailability());
            item.setNote(dto.getNote());
            item.setChecked(dto.getChecked());
            item.setSortOrder(order++);
            sourceItemRepository.save(item);
        }

        order = 0;
        for (DataPayload.CropDto dto : payload.getCrops()) {
            CropItem crop = new CropItem();
            crop.setId(dto.getId());
            crop.setName(dto.getName());
            crop.setStatus(dto.getStatus());
            crop.setNote(dto.getNote());
            crop.setSortOrder(order++);
            cropItemRepository.save(crop);

            int subOrder = 0;
            for (String alias : dto.getAliases()) {
                CropAlias entity = new CropAlias();
                entity.setCropId(dto.getId());
                entity.setAlias(alias);
                entity.setSortOrder(subOrder++);
                cropAliasRepository.save(entity);
            }

            /* fields 与 evidence 的键集合一致；缺失的键补空串，保证两者键集合相同 */
            java.util.Map<String, String> fields = dto.getFields();
            java.util.Map<String, String> evidence = dto.getEvidence();
            int fieldOrder = 0;
            for (Map.Entry<String, String> entry : fields.entrySet()) {
                CropFieldValue value = new CropFieldValue();
                value.setCropId(dto.getId());
                value.setFieldKey(entry.getKey());
                value.setFieldValue(entry.getValue());
                value.setEvidence(evidence == null ? "" : evidence.get(entry.getKey()));
                value.setSortOrder(fieldOrder++);
                cropFieldValueRepository.save(value);
            }
            if (evidence != null) {
                for (Map.Entry<String, String> entry : evidence.entrySet()) {
                    if (fields.containsKey(entry.getKey())) {
                        continue;
                    }
                    CropFieldValue value = new CropFieldValue();
                    value.setCropId(dto.getId());
                    value.setFieldKey(entry.getKey());
                    value.setFieldValue("");
                    value.setEvidence(entry.getValue());
                    value.setSortOrder(fieldOrder++);
                    cropFieldValueRepository.save(value);
                }
            }

            subOrder = 0;
            for (String sourceId : dto.getLinkedSources()) {
                CropLinkedSource linked = new CropLinkedSource();
                linked.setCropId(dto.getId());
                linked.setSourceId(sourceId);
                linked.setSortOrder(subOrder++);
                cropLinkedSourceRepository.save(linked);
            }
        }

        order = 0;
        for (DataPayload.ContentDto dto : payload.getContent()) {
            ContentItem item = new ContentItem();
            item.setId(dto.getId());
            item.setTitle(dto.getTitle());
            item.setKind(dto.getKind());
            item.setSourceId(dto.getSourceId());
            item.setOrigin(dto.getOrigin());
            item.setAttribution(dto.getAttribution());
            item.setBody(dto.getBody());
            item.setUpdated(dto.getUpdated());
            item.setSortOrder(order++);
            contentItemRepository.save(item);

            int tagOrder = 0;
            for (String tag : dto.getTags()) {
                ContentTag entityTag = new ContentTag();
                entityTag.setContentId(dto.getId());
                entityTag.setTag(tag);
                entityTag.setSortOrder(tagOrder++);
                contentTagRepository.save(entityTag);
            }
        }
    }
}
