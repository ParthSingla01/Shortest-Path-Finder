package com.parth.routing.graph;

import jakarta.servlet.FilterChain;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class PublicApiGuardTest {
    private static final Clock NOW = Clock.fixed(Instant.parse("2026-01-01T01:01:00Z"), ZoneOffset.UTC);
    private static MockHttpServletRequest request(String method, String path) {
        MockHttpServletRequest req = new MockHttpServletRequest(method, path);
        req.setServletPath(path);
        if ("POST".equals(method)) req.setContent("{}".getBytes(java.nio.charset.StandardCharsets.UTF_8));
        return req;
    }
    @Test void disabledAndStaticRequestsPassThrough() throws Exception {
        FilterChain chain = mock(FilterChain.class);
        var req = request("GET", "/api/route");
        var res = new MockHttpServletResponse();
        new PublicApiGuard(false, NOW, 0, 0, 0).doFilter(req, res, chain);
        verify(chain).doFilter(req, res);
        var stat = request("GET", "/assets/app.js");
        var statRes = new MockHttpServletResponse();
        new PublicApiGuard(true, NOW, 0, 0, 0).doFilter(stat, statRes, chain);
        verify(chain).doFilter(stat, statRes);
    }
    @Test void readBudgetIsSharedAndCannotBeResetBySpoofedHeaders() throws Exception {
        var guard = new PublicApiGuard(true, NOW, 1, 1, 1);
        FilterChain chain = mock(FilterChain.class);
        var first = request("GET", "/api/route");
        var second = request("GET", "/api/route");
        first.addHeader("X-Forwarded-For", "1.1.1.1");
        second.addHeader("X-Forwarded-For", "2.2.2.2");
        guard.doFilter(first, new MockHttpServletResponse(), chain);
        var response = new MockHttpServletResponse();
        guard.doFilter(second, response, chain);
        assertEquals(429, response.getStatus());
        assertEquals("60", response.getHeader("Retry-After"));
        verify(chain, times(1)).doFilter(any(), any());
    }
    @Test void postBudgetAndMethodAndSizeLimits() throws Exception {
        var guard = new PublicApiGuard(true, NOW, 10, 10, 1);
        FilterChain chain = mock(FilterChain.class);
        var oversized = request("POST", "/api/assistant/interpret");
        oversized.setContent(new byte[4097]);
        var badSize = new MockHttpServletResponse();
        guard.doFilter(oversized, badSize, chain);
        assertEquals(413, badSize.getStatus());
        var methodRes = new MockHttpServletResponse();
        guard.doFilter(request("PUT", "/api/assistant/interpret"), methodRes, chain);
        assertEquals(405, methodRes.getStatus());
        guard.doFilter(request("POST", "/api/assistant/interpret"), new MockHttpServletResponse(), chain);
        var tooMany = new MockHttpServletResponse();
        guard.doFilter(request("POST", "/api/assistant/interpret"), tooMany, chain);
        assertEquals(429, tooMany.getStatus());
        verify(chain, times(1)).doFilter(any(), any());
    }
    @Test void onlyOneRouteRunsAtATimeAndPermitIsReleased() throws Exception {
        var guard = new PublicApiGuard(true, NOW, 10, 10, 10);
        CountDownLatch entered = new CountDownLatch(1);
        CountDownLatch release = new CountDownLatch(1);
        AtomicReference<Throwable> error = new AtomicReference<>();
        FilterChain slow = (req, res) -> {
            entered.countDown();
            try { if (!release.await(5, TimeUnit.SECONDS)) throw new IllegalStateException("timed out"); }
            catch (InterruptedException e) { Thread.currentThread().interrupt(); throw new IllegalStateException(e); }
        };
        Thread thread = new Thread(() -> {
            try { guard.doFilter(request("GET", "/api/route"), new MockHttpServletResponse(), slow); }
            catch (Throwable e) { error.set(e); }
        });
        thread.start();
        try {
            assertTrue(entered.await(5, TimeUnit.SECONDS));
            var response = new MockHttpServletResponse();
            guard.doFilter(request("GET", "/api/route"), response, mock(FilterChain.class));
            assertEquals(429, response.getStatus());
        } finally { release.countDown(); thread.join(6000); }
        assertNull(error.get());
        var after = new MockHttpServletResponse();
        FilterChain chain = mock(FilterChain.class);
        guard.doFilter(request("GET", "/api/route"), after, chain);
        verify(chain).doFilter(any(), any());
    }
}
