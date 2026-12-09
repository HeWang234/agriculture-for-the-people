package com.agri.web;

import com.agri.auth.AuthGuard;
import com.agri.auth.LoginRateLimiter;
import com.agri.auth.SessionStore;
import com.agri.config.AgriProperties;
import com.agri.dto.ContentRequest;
import com.agri.dto.DataPayload;
import com.agri.service.BuildService;
import com.agri.service.DataAssembler;
import com.agri.service.DataMutationService;
import com.agri.service.DataValidator;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 内容管理 API。
 *
 * <p>契约与原 Node 版 {@code server/api.js} 逐条对齐，前端 {@code admin.js} 无需改动：
 * <ul>
 *   <li>{@code GET  /api/health}、{@code GET /api/data}、{@code GET /api/auth/session} 公开可读</li>
 *   <li>{@code POST /api/auth/login}、{@code POST /api/auth/logout}</li>
 *   <li>{@code PUT  /api/site}、{@code POST /api/build}</li>
 *   <li>{@code POST /api/content}、{@code PUT|DELETE /api/content/{id}}</li>
 *   <li>{@code PUT  /api/crops/{id}/fields/{key}}</li>
 * </ul>
 *
 * <p>响应头统一带 {@code Cache-Control: no-store}，与原版一致。
 */
@RestController
@RequestMapping("/api")
public class ApiController {

    private final DataAssembler assembler;
    private final DataValidator validator;
    private final DataMutationService mutationService;
    private final BuildService buildService;
    private final AuthGuard authGuard;
    private final SessionStore sessionStore;
    private final LoginRateLimiter rateLimiter;
    private final AgriProperties properties;

    public ApiController(DataAssembler assembler,
                         DataValidator validator,
                         DataMutationService mutationService,
                         BuildService buildService,
                         AuthGuard authGuard,
                         SessionStore sessionStore,
                         LoginRateLimiter rateLimiter,
                         AgriProperties properties) {
        this.assembler = assembler;
        this.validator = validator;
        this.mutationService = mutationService;
        this.buildService = buildService;
        this.authGuard = authGuard;
        this.sessionStore = sessionStore;
        this.rateLimiter = rateLimiter;
        this.properties = properties;
    }

    /* ---------------- 公开只读 ---------------- */

    @GetMapping("/health")
    public ResponseEntity<Map<String, Object>> health(HttpServletRequest request) {
        Map<String, Object> body = new LinkedHashMap<String, Object>();
        body.put("ok", true);
        /* 原版字段名是 node；这里保留该键以兼容前端，同时增加 java 键 */
        body.put("node", System.getProperty("java.version"));
        body.put("java", System.getProperty("java.version"));
        body.put("authMode", authGuard.mode());
        body.put("authenticated", authGuard.canWrite(request));
        body.put("staticMode", staticModeName());
        return json(HttpStatus.OK, body);
    }

    @GetMapping("/data")
    public ResponseEntity<DataPayload> data() {
        return json(HttpStatus.OK, assembler.load());
    }

    @GetMapping("/auth/session")
    public ResponseEntity<Map<String, Object>> session(HttpServletRequest request) {
        String user = authGuard.currentUser(request);
        Map<String, Object> body = new LinkedHashMap<String, Object>();
        body.put("authenticated", user != null);
        body.put("user", user);
        body.put("authMode", authGuard.mode());
        return json(HttpStatus.OK, body);
    }

    /* ---------------- 登录与登出 ---------------- */

    @PostMapping("/auth/login")
    public ResponseEntity<Map<String, Object>> login(@RequestBody(required = false) LoginRequest body,
                                                     HttpServletRequest request,
                                                     HttpServletResponse response) {
        if (!authGuard.isSessionMode()) {
            throw ApiException.forbidden(
                    "服务端未配置 ADMIN_USER / ADMIN_PASSWORD，无法登录；本机可直接访问写接口");
        }

        LoginRateLimiter.Gate gate = rateLimiter.check(request);
        if (!gate.isAllowed()) {
            Map<String, Object> error = new LinkedHashMap<String, Object>();
            error.put("error", "登录尝试过于频繁，请稍后再试");
            return ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS)
                    .header(HttpHeaders.RETRY_AFTER, String.valueOf(gate.getRetryAfterSeconds()))
                    .header(HttpHeaders.CACHE_CONTROL, "no-store")
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(error);
        }

        String username = body == null ? null : body.getUsername();
        String password = body == null ? null : body.getPassword();
        if (!authGuard.verifyLogin(username, password)) {
            rateLimiter.recordFail(request);
            throw ApiException.unauthorized("用户名或密码错误");
        }

        rateLimiter.clear(request);
        String sessionId = sessionStore.createSession(username);
        sessionStore.writeCookie(request, response, sessionId,
                properties.getSession().ttlSeconds());

        Map<String, Object> result = new LinkedHashMap<String, Object>();
        result.put("ok", true);
        result.put("user", String.valueOf(username));
        return json(HttpStatus.OK, result);
    }

    @PostMapping("/auth/logout")
    public ResponseEntity<Map<String, Object>> logout(HttpServletRequest request,
                                                      HttpServletResponse response) {
        sessionStore.destroy(sessionStore.sessionIdFrom(request));
        sessionStore.writeCookie(request, response, "", 0);

        Map<String, Object> result = new LinkedHashMap<String, Object>();
        result.put("ok", true);
        return json(HttpStatus.OK, result);
    }

    /* ---------------- 写接口 ---------------- */

    @PutMapping("/site")
    public ResponseEntity<Map<String, Object>> updateSite(@RequestBody DataPayload.SiteDto body,
                                                          HttpServletRequest request) {
        requireWrite(request);
        DataPayload.SiteDto site = mutationService.replaceSite(body);

        Map<String, Object> result = new LinkedHashMap<String, Object>();
        result.put("ok", true);
        result.put("site", site);
        return json(HttpStatus.OK, result);
    }

    @PostMapping("/build")
    public ResponseEntity<Map<String, Object>> build(HttpServletRequest request) {
        requireWrite(request);
        List<String> errors = validator.validate(assembler.load());
        if (!errors.isEmpty()) {
            throw new ApiException(400, "数据校验失败", errors);
        }
        String dist = buildService.build();
        if (dist == null) {
            throw new ApiException(500, "构建失败");
        }

        Map<String, Object> result = new LinkedHashMap<String, Object>();
        result.put("ok", true);
        result.put("message", "已生成 dist/ 静态快照（供 GitHub Pages 使用）；"
                + "自有服务器部署直接读取 API，无需此步骤");
        return json(HttpStatus.OK, result);
    }

    @PostMapping("/content")
    public ResponseEntity<Map<String, Object>> createContent(@RequestBody ContentRequest body,
                                                             HttpServletRequest request) {
        requireWrite(request);
        DataPayload.ContentDto item = mutationService.createContent(body);

        Map<String, Object> result = new LinkedHashMap<String, Object>();
        result.put("ok", true);
        result.put("item", item);
        return json(HttpStatus.CREATED, result);
    }

    @PutMapping("/content/{id}")
    public ResponseEntity<Map<String, Object>> updateContent(@PathVariable("id") String id,
                                                             @RequestBody ContentRequest body,
                                                             HttpServletRequest request) {
        requireWrite(request);
        DataPayload.ContentDto item = mutationService.updateContent(id, body);

        Map<String, Object> result = new LinkedHashMap<String, Object>();
        result.put("ok", true);
        result.put("item", item);
        return json(HttpStatus.OK, result);
    }

    @DeleteMapping("/content/{id}")
    public ResponseEntity<Map<String, Object>> deleteContent(@PathVariable("id") String id,
                                                             HttpServletRequest request) {
        requireWrite(request);
        mutationService.deleteContent(id);

        Map<String, Object> result = new LinkedHashMap<String, Object>();
        result.put("ok", true);
        result.put("removed", id);
        return json(HttpStatus.OK, result);
    }

    @PutMapping("/crops/{cropId}/fields/{fieldKey}")
    public ResponseEntity<Map<String, Object>> updateCropField(@PathVariable("cropId") String cropId,
                                                               @PathVariable("fieldKey") String fieldKey,
                                                               @RequestBody CropFieldRequest body,
                                                               HttpServletRequest request) {
        requireWrite(request);
        String value = body == null ? null : body.getValue();
        String evidence = body == null ? null : body.getEvidence();
        DataPayload.CropDto crop = mutationService.updateCropField(cropId, fieldKey, value, evidence);

        Map<String, Object> result = new LinkedHashMap<String, Object>();
        result.put("ok", true);
        result.put("crop", crop);
        return json(HttpStatus.OK, result);
    }

    /* ---------------- 内部工具 ---------------- */

    /**
     * 写权限校验。错误文案与状态码与原 Node 版完全一致。
     */
    private void requireWrite(HttpServletRequest request) {
        if (authGuard.canWrite(request)) {
            return;
        }
        if (!authGuard.isSessionMode()) {
            throw ApiException.forbidden(
                    "写操作未授权：未配置 ADMIN_USER / ADMIN_PASSWORD，仅允许本机回环地址写入");
        }
        throw ApiException.unauthorized("写操作未授权：请先登录");
    }

    private String staticModeName() {
        switch (properties.getStaticMode()) {
            case DIST:
                return "dist";
            case NONE:
                return "none";
            case CLIENT:
            default:
                return "client";
        }
    }

    private static <T> ResponseEntity<T> json(HttpStatus status, T body) {
        return ResponseEntity.status(status)
                .header(HttpHeaders.CACHE_CONTROL, "no-store")
                .contentType(MediaType.APPLICATION_JSON)
                .body(body);
    }

    /** 登录请求体。 */
    public static class LoginRequest {
        private String username;
        private String password;

        public String getUsername() {
            return username;
        }

        public void setUsername(String username) {
            this.username = username;
        }

        public String getPassword() {
            return password;
        }

        public void setPassword(String password) {
            this.password = password;
        }
    }

    /** 作物字段更新请求体。 */
    public static class CropFieldRequest {
        private String value;
        private String evidence;

        public String getValue() {
            return value;
        }

        public void setValue(String value) {
            this.value = value;
        }

        public String getEvidence() {
            return evidence;
        }

        public void setEvidence(String evidence) {
            this.evidence = evidence;
        }
    }
}
