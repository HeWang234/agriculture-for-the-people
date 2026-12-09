package com.agri.service;

import com.agri.dto.DataPayload;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 校验规则测试：与原 {@code server/core.js} 的 {@code validate()} 逐条对应。
 */
class DataValidatorTest {

    private final DataValidator validator = new DataValidator();

    /** 构造一份最小可通过校验的数据。 */
    private DataPayload valid() {
        DataPayload payload = new DataPayload();

        DataPayload.SiteDto site = new DataPayload.SiteDto();
        site.setTitle("站点");
        site.setCategories(new ArrayList<DataPayload.CategoryDto>(
                Collections.singletonList(new DataPayload.CategoryDto("policy", "政策", ""))));
        site.setCropFields(new ArrayList<DataPayload.CropFieldDto>(
                Collections.singletonList(new DataPayload.CropFieldDto("sowing", "播期"))));
        payload.setSite(site);

        DataPayload.SourceDto source = new DataPayload.SourceDto();
        source.setId("s1");
        source.setName("来源一");
        source.setCategory("policy");
        source.setUrl("https://example.com/");
        source.setReuse("open");
        source.setAvailability("online");
        payload.setSources(new ArrayList<DataPayload.SourceDto>(Collections.singletonList(source)));

        return payload;
    }

    @Test
    void acceptsMinimalValidData() {
        assertTrue(validator.validate(valid()).isEmpty());
    }

    @Test
    void rejectsMissingSiteTitle() {
        DataPayload payload = valid();
        payload.getSite().setTitle("");
        List<String> errors = validator.validate(payload);
        assertTrue(errors.contains("site.title 缺失"));
    }

    @Test
    void rejectsEmptyCategories() {
        DataPayload payload = valid();
        payload.getSite().setCategories(new ArrayList<DataPayload.CategoryDto>());
        assertTrue(validator.validate(payload).contains("site.categories 为空"));
    }

    @Test
    void rejectsUnknownCategory() {
        DataPayload payload = valid();
        payload.getSources().get(0).setCategory("nope");
        assertTrue(validator.validate(payload).contains("sources[0] 分类无效：nope"));
    }

    @Test
    void rejectsNonHttpUrl() {
        DataPayload payload = valid();
        payload.getSources().get(0).setUrl("ftp://example.com/");
        assertTrue(validator.validate(payload).contains("sources[0] url 无效"));
    }

    @Test
    void allowsEmptyLicenseUrlButRejectsInvalidOne() {
        DataPayload payload = valid();
        payload.getSources().get(0).setLicenseUrl("");
        assertTrue(validator.validate(payload).isEmpty(), "空串 licenseUrl 应被允许");

        payload.getSources().get(0).setLicenseUrl("javascript:alert(1)");
        assertTrue(validator.validate(payload).contains("sources[0] licenseUrl 无效"));
    }

    @Test
    void rejectsInvalidReuseAndAvailability() {
        DataPayload payload = valid();
        payload.getSources().get(0).setReuse("whatever");
        payload.getSources().get(0).setAvailability("maybe");
        List<String> errors = validator.validate(payload);
        assertTrue(errors.contains("sources[0] reuse 无效"));
        assertTrue(errors.contains("sources[0] availability 无效"));
    }

    @Test
    void rejectsDuplicateSourceId() {
        DataPayload payload = valid();
        DataPayload.SourceDto second = new DataPayload.SourceDto();
        second.setId("s1");
        second.setName("来源二");
        second.setCategory("policy");
        second.setUrl("https://example.org/");
        second.setReuse("open");
        second.setAvailability("online");
        payload.getSources().add(second);
        assertTrue(validator.validate(payload).contains("sources id 重复：s1"));
    }

    @Test
    void rejectsContentReferencingMissingSource() {
        DataPayload payload = valid();
        DataPayload.ContentDto item = new DataPayload.ContentDto();
        item.setId("c1");
        item.setTitle("内容");
        item.setBody("");
        item.setSourceId("no-such");
        payload.setContent(new ArrayList<DataPayload.ContentDto>(Collections.singletonList(item)));
        assertTrue(validator.validate(payload)
                .contains("content[0] 引用了不存在的来源：no-such"));
    }

    @Test
    void allowsContentWithoutSource() {
        DataPayload payload = valid();
        DataPayload.ContentDto item = new DataPayload.ContentDto();
        item.setId("c1");
        item.setTitle("内容");
        item.setBody("");
        item.setSourceId("");
        payload.setContent(new ArrayList<DataPayload.ContentDto>(Collections.singletonList(item)));
        assertTrue(validator.validate(payload).isEmpty(), "空串 sourceId 表示未关联，应被允许");
    }

    @Test
    void rejectsNullBody() {
        DataPayload payload = valid();
        DataPayload.ContentDto item = new DataPayload.ContentDto();
        item.setId("c1");
        item.setTitle("内容");
        item.setBody(null);
        payload.setContent(new ArrayList<DataPayload.ContentDto>(Collections.singletonList(item)));
        assertTrue(validator.validate(payload).contains("content[0] body 必须为字符串"));
    }

    @Test
    void rejectsUnknownCropFieldKey() {
        DataPayload payload = valid();
        DataPayload.CropDto crop = new DataPayload.CropDto();
        crop.setId("rice");
        Map<String, String> fields = new LinkedHashMap<String, String>();
        fields.put("sowing", "播期");
        fields.put("unknown", "未知");
        crop.setFields(fields);
        payload.setCrops(new ArrayList<DataPayload.CropDto>(Collections.singletonList(crop)));
        assertTrue(validator.validate(payload).contains("crops[0] 未知字段：unknown"));
    }

    @Test
    void acceptsCropWithDefinedFieldsOnly() {
        DataPayload payload = valid();
        DataPayload.CropDto crop = new DataPayload.CropDto();
        crop.setId("rice");
        Map<String, String> fields = new LinkedHashMap<String, String>();
        fields.put("sowing", "播期");
        crop.setFields(fields);
        payload.setCrops(new ArrayList<DataPayload.CropDto>(Collections.singletonList(crop)));
        assertTrue(validator.validate(payload).isEmpty());
    }

    @Test
    void rejectsDuplicateIdsAcrossCollections() {
        DataPayload payload = valid();
        DataPayload.ContentDto a = new DataPayload.ContentDto();
        a.setId("dup");
        a.setTitle("甲");
        a.setBody("");
        DataPayload.ContentDto b = new DataPayload.ContentDto();
        b.setId("dup");
        b.setTitle("乙");
        b.setBody("");
        payload.setContent(new ArrayList<DataPayload.ContentDto>(Arrays.asList(a, b)));
        assertTrue(validator.validate(payload).contains("content id 重复：dup"));
    }

    @Test
    void rejectsNullData() {
        assertEquals(1, validator.validate(null).size());
    }
}
