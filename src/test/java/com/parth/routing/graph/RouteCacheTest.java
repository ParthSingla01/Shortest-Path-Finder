package com.parth.routing.graph;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;
import tools.jackson.databind.ObjectMapper;

import java.time.Duration;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class RouteCacheTest {

    private StringRedisTemplate redis;
    private ValueOperations<String, String> values;
    private RouteCache cache;

    @BeforeEach
    @SuppressWarnings("unchecked")
    void setUp() {
        redis = mock(StringRedisTemplate.class);
        values = mock(ValueOperations.class);
        when(redis.opsForValue()).thenReturn(values);
        cache = new RouteCache(redis);
    }

    @Test
    void readsValidCachedRoute() {
        RouteCache.CachedRoute expected =
                new RouteCache.CachedRoute(12.5, List.of(0, 1, 2));

        String json = new ObjectMapper().writeValueAsString(expected);
        when(values.get("key")).thenReturn(json);

        assertEquals(expected, cache.get("key", 0, 2, 3).orElseThrow());
    }

    @Test
    void missingKeyIsACacheMiss() {
        when(values.get("key")).thenReturn(null);

        assertTrue(cache.get("key", 0, 2, 3).isEmpty());
    }

    @Test
    void writesRouteWithExpiry() {
        RouteCache.CachedRoute route =
                new RouteCache.CachedRoute(12.5, List.of(0, 1, 2));

        cache.put("key", route, 0, 2, 3);

        String json = new ObjectMapper().writeValueAsString(route);
        verify(values).set("key", json, Duration.ofMinutes(15));
    }

    @Test
    void invalidJsonIsACacheMiss() {
        when(values.get("key")).thenReturn("{not-json");

        assertTrue(cache.get("key", 0, 2, 3).isEmpty());
    }

    @Test
    void routeWithWrongEndpointsIsACacheMiss() {
        RouteCache.CachedRoute wrong =
                new RouteCache.CachedRoute(12.5, List.of(0, 1));

        when(values.get("key"))
                .thenReturn(new ObjectMapper().writeValueAsString(wrong));

        assertTrue(cache.get("key", 0, 2, 3).isEmpty());
    }

    @Test
    void rejectsInvalidRouteBeforeWriting() {
        RouteCache.CachedRoute invalid =
                new RouteCache.CachedRoute(-1.0, List.of(0, 2));

        assertThrows(IllegalArgumentException.class,
                () -> cache.put("key", invalid, 0, 2, 3));

        verify(values, never()).set(anyString(), anyString(), any(Duration.class));
    }

    @Test
    void redisReadFailureIsACacheMiss() {
        when(values.get("key"))
                .thenThrow(new DataAccessResourceFailureException("offline"));

        assertTrue(cache.get("key", 0, 2, 3).isEmpty());
    }

    @Test
    void redisWriteFailureDoesNotThrow() {
        doThrow(new DataAccessResourceFailureException("offline"))
                .when(values)
                .set(eq("key"), anyString(), eq(Duration.ofMinutes(15)));

        RouteCache.CachedRoute route =
                new RouteCache.CachedRoute(12.5, List.of(0, 1, 2));

        assertDoesNotThrow(() -> cache.put("key", route, 0, 2, 3));
    }
}