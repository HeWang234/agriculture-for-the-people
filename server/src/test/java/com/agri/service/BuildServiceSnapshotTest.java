package com.agri.service;

import com.agri.dto.DataPayload;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Collections;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 快照序列化测试：确保正文中的 {@code </script>} 不会提前结束内联脚本。
 *
 * <p>这是 {@code dist/data.js} 能被浏览器安全加载的前提。
 */
class BuildServiceSnapshotTest {

    private final ObjectMapper objectMapper = new ObjectMapper();

    private BuildService newService() {
        return new BuildService(null, null, objectMapper);
    }

    @Test
    void escapesClosingScriptTag() {
        DataPayload payload = new DataPayload();
        DataPayload.ContentDto item = new DataPayload.ContentDto();
        item.setId("x");
        item.setTitle("标题含 </script> 与 <b>标签</b>");
        item.setBody("正文\n第二行 </script><script>alert(1)</script>");
        item.setTags(new ArrayList<String>(Collections.singletonList("标签</script>")));
        payload.setContent(new ArrayList<DataPayload.ContentDto>(Collections.singletonList(item)));

        String script = newService().dataScript(payload);

        assertFalse(script.contains("</script>"),
                "快照中不得出现原始 </script>，否则会提前结束内联脚本");
        assertTrue(script.contains("\\u003c"), "尖括号必须转义为 \\u003c");
        assertTrue(script.startsWith("window.AGRI_DATA = "), "快照必须以全局变量赋值开头");
        assertTrue(script.endsWith(";\n"), "快照必须以分号加换行结尾");
    }

    @Test
    void producesParseableJson() throws Exception {
        DataPayload payload = new DataPayload();
        DataPayload.SiteDto site = new DataPayload.SiteDto();
        site.setTitle("测试站点");
        payload.setSite(site);

        DataPayload.ContentDto item = new DataPayload.ContentDto();
        item.setId("a");
        item.setTitle("含\"引号\"与\\反斜杠");
        item.setBody("换行\n制表\t与 </script>");
        payload.setContent(new ArrayList<DataPayload.ContentDto>(Collections.singletonList(item)));

        String script = newService().dataScript(payload);
        String json = script.substring("window.AGRI_DATA = ".length(), script.length() - 2);

        DataPayload parsed = objectMapper.readValue(json, DataPayload.class);
        assertEquals("测试站点", parsed.getSite().getTitle());
        assertEquals(1, parsed.getContent().size());
        assertEquals("含\"引号\"与\\反斜杠", parsed.getContent().get(0).getTitle());
        assertEquals("换行\n制表\t与 </script>", parsed.getContent().get(0).getBody());
    }

    @Test
    void keepsEmptyCollections() {
        DataPayload payload = new DataPayload();
        String script = newService().dataScript(payload);
        assertTrue(script.contains("\"sources\":[]"), "空数组必须输出为 []，不能省略");
        assertTrue(script.contains("\"crops\":[]"));
        assertTrue(script.contains("\"content\":[]"));
    }
}
