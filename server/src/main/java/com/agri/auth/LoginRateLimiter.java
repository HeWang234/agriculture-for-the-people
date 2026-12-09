package com.agri.auth;

import com.agri.config.AgriProperties;
import org.springframework.stereotype.Component;

import javax.servlet.http.HttpServletRequest;
import java.util.Iterator;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 登录失败限流：按来源 IP 计数。
 *
 * <p>与原 Node 版一致：窗口内失败次数达到上限后拒绝登录，返回剩余等待秒数；
 * 登录成功后清空该 IP 的计数。
 */
@Component
public class LoginRateLimiter {

    /** 防止内存无限增长的上限；达到后先清理过期项。 */
    private static final int MAX_ENTRIES = 2000;

    private final Map<String, Record> attempts = new ConcurrentHashMap<String, Record>();
    private final AgriProperties properties;

    public LoginRateLimiter(AgriProperties properties) {
        this.properties = properties;
    }

    private static final class Record {
        private int fails;
        private final long resetAt;

        Record(int fails, long resetAt) {
            this.fails = fails;
            this.resetAt = resetAt;
        }
    }

    /** 限流检查结果。 */
    public static final class Gate {
        private final boolean allowed;
        private final long retryAfterSeconds;

        Gate(boolean allowed, long retryAfterSeconds) {
            this.allowed = allowed;
            this.retryAfterSeconds = retryAfterSeconds;
        }

        public boolean isAllowed() {
            return allowed;
        }

        public long getRetryAfterSeconds() {
            return retryAfterSeconds;
        }
    }

    public Gate check(HttpServletRequest request) {
        String ip = clientIp(request);
        long now = System.currentTimeMillis();
        Record record = attempts.get(ip);
        if (record == null || record.resetAt <= now) {
            return new Gate(true, 0);
        }
        if (record.fails >= properties.getRateLimit().getMaxFails()) {
            long retryAfter = (record.resetAt - now + 999) / 1000;
            return new Gate(false, Math.max(retryAfter, 1));
        }
        return new Gate(true, 0);
    }

    public void recordFail(HttpServletRequest request) {
        if (attempts.size() >= MAX_ENTRIES) {
            prune();
        }
        String ip = clientIp(request);
        long now = System.currentTimeMillis();
        long resetAt = now + properties.getRateLimit().getWindowMinutes() * 60L * 1000L;

        Record existing = attempts.get(ip);
        if (existing == null || existing.resetAt <= now) {
            attempts.put(ip, new Record(1, resetAt));
            return;
        }
        synchronized (existing) {
            existing.fails += 1;
        }
    }

    public void clear(HttpServletRequest request) {
        attempts.remove(clientIp(request));
    }

    private void prune() {
        long now = System.currentTimeMillis();
        Iterator<Map.Entry<String, Record>> iterator = attempts.entrySet().iterator();
        while (iterator.hasNext()) {
            if (iterator.next().getValue().resetAt <= now) {
                iterator.remove();
            }
        }
    }

    /** 与原 Node 版一致：取 socket 远端地址，不信任 X-Forwarded-For（避免伪造绕过限流）。 */
    public static String clientIp(HttpServletRequest request) {
        String remote = request.getRemoteAddr();
        return remote == null || remote.isEmpty() ? "unknown" : remote;
    }
}
