package com.agri.web;

import org.springframework.boot.web.servlet.error.ErrorController;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import javax.servlet.RequestDispatcher;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 接管容器级错误（404 / 405 等），统一返回 {@code {"error": "..."}}。
 *
 * <p>Spring 默认的错误响应是 {@code {"timestamp","status","error","path"}}，
 * 与本项目其余接口的格式不一致，前端 {@code admin.js} 只读 {@code payload.error}，
 * 因此这里必须覆盖。
 *
 * <p>同时把根路径 {@code /} 映射到 {@code index.html}（与原 Node 版一致）。
 */
@RestController
public class RootController implements ErrorController {

    /** 根路径重定向到首页。 */
    @RequestMapping(value = "/", produces = MediaType.TEXT_HTML_VALUE)
    public ResponseEntity<Void> root() {
        return ResponseEntity.status(HttpStatus.FOUND)
                .header(HttpHeaders.LOCATION, "/index.html")
                .build();
    }

    /**
     * 容器错误兜底：/error 会被 Spring 转发到这里。
     *
     * <p>关键点：必须先 {@code resetBuffer()} 清掉容器已写入的默认错误体，
     * 否则响应会变成两份 JSON 拼接（实测 76 字节 = 两份各 38 字节）。
     */
    @RequestMapping("/error")
    public ResponseEntity<Map<String, Object>> error(HttpServletRequest request,
                                                     HttpServletResponse response) {
        Object statusAttr = request.getAttribute(RequestDispatcher.ERROR_STATUS_CODE);
        int status = statusAttr instanceof Integer ? (Integer) statusAttr : 500;

        Object pathAttr = request.getAttribute(RequestDispatcher.ERROR_REQUEST_URI);
        String path = pathAttr == null ? request.getRequestURI() : String.valueOf(pathAttr);

        /* Servlet 规范没有 ERROR_METHOD 常量；/error 是转发过来的，直接取当前请求方法即可 */
        String method = request.getMethod();

        String message;
        if (status == HttpStatus.NOT_FOUND.value()) {
            message = path.startsWith("/api/")
                    ? "未知接口：" + method + " " + path
                    : "资源不存在：" + path;
        } else if (status == HttpStatus.METHOD_NOT_ALLOWED.value()) {
            message = "不支持的请求方法：" + method;
        } else if (status == HttpStatus.FORBIDDEN.value()) {
            message = "禁止访问：" + path;
        } else if (status == HttpStatus.BAD_REQUEST.value()) {
            message = "请求不合法：" + path;
        } else {
            message = "请求失败：HTTP " + status + " " + path;
        }

        Map<String, Object> body = new LinkedHashMap<String, Object>();
        body.put("error", message);

        /* 清空容器已写入缓冲区的默认错误体，保证只输出一份 JSON */
        if (!response.isCommitted()) {
            response.resetBuffer();
        }
        return ResponseEntity.status(status)
                .header(HttpHeaders.CACHE_CONTROL, "no-store")
                .contentType(MediaType.APPLICATION_JSON)
                .body(body);
    }
}
