package com.parth.routing.graph;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.concurrent.Semaphore;

/**
 * Conservative, process-local limits for the single-instance public demo.
 * Not authentication, a persistent quota, or a substitute for provider limits.
 * These counters are reset whenever the process restarts.
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
public final class PublicApiGuard extends OncePerRequestFilter {
    private static final long MAX_POST_BYTES = 4096;
    private final boolean enabled;
    private final Clock clock;
    private final int readLimit;
    private final int writeLimit;
    private final int dailyWriteLimit;
    private final Semaphore reads = new Semaphore(1);
    private final Semaphore writes = new Semaphore(1);
    private long minute = Long.MIN_VALUE;
    private int readCount;
    private int writeCount;
    private LocalDate day;
    private int dailyWriteCount;

    @Autowired
    public PublicApiGuard(@Value("${routing.public-limits.enabled:false}") boolean enabled) {
        this(enabled, Clock.systemUTC(), 60, 6, 40);
    }

    // Configurable limits and clock are for deterministic tests only.
    PublicApiGuard(boolean enabled, Clock clock, int readLimit, int writeLimit, int dailyWriteLimit) {
        this.enabled = enabled;
        this.clock = clock;
        this.readLimit = readLimit;
        this.writeLimit = writeLimit;
        this.dailyWriteLimit = dailyWriteLimit;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
                                    FilterChain chain) throws ServletException, IOException {
        String rawPath = request.getRequestURI();
        String servletPath = request.getServletPath();
        boolean api = (rawPath != null && rawPath.startsWith("/api"))
                || (servletPath != null && servletPath.startsWith("/api"));
        if (!enabled || !api) {
            chain.doFilter(request, response);
            return;
        }

        boolean isRead = "GET".equals(request.getMethod());
        boolean isWrite = "POST".equals(request.getMethod());
        if (!isRead && !isWrite) {
            reject(response, 405, "Method not allowed", null);
            return;
        }
        if (isWrite) {
            long length = request.getContentLengthLong();
            if (length < 0) {
                reject(response, 411, "Content-Length required", null);
                return;
            }
            if (length > MAX_POST_BYTES) {
                reject(response, 413, "Request body too large", null);
                return;
            }
        }

        Semaphore permit = isRead ? reads : writes;
        if (!permit.tryAcquire()) {
            reject(response, 429, "The service is busy; try again shortly", "5");
            return;
        }
        try {
            if (!takeBudget(isWrite)) {
                reject(response, 429, "Request limit reached; try again later", "60");
                return;
            }
            chain.doFilter(request, response);
        } finally {
            permit.release();
        }
    }

    private synchronized boolean takeBudget(boolean write) {
        long currentMinute = Math.floorDiv(clock.instant().getEpochSecond(), 60);
        if (minute != currentMinute) {
            minute = currentMinute;
            readCount = 0;
            writeCount = 0;
        }
        LocalDate currentDay = LocalDate.now(clock.withZone(ZoneOffset.UTC));
        if (!currentDay.equals(day)) {
            day = currentDay;
            dailyWriteCount = 0;
        }
        if (write) {
            if (writeCount >= writeLimit || dailyWriteCount >= dailyWriteLimit) return false;
            writeCount++;
            dailyWriteCount++;
        } else {
            if (readCount >= readLimit) return false;
            readCount++;
        }
        return true;
    }

    private static void reject(HttpServletResponse response, int status, String message, String retryAfter)
            throws IOException {
        response.setStatus(status);
        response.setHeader("Cache-Control", "no-store");
        if (retryAfter != null) response.setHeader("Retry-After", retryAfter);
        response.setContentType("application/json");
        response.getWriter().write("{\"error\":\"" + message + "\"}");
    }
}
