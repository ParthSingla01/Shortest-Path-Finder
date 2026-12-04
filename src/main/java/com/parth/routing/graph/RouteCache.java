package com.parth.routing.graph;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataAccessException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;

import java.time.Duration;
import java.util.List;
import java.util.Optional;

@Component
public class RouteCache {

    private static final Logger log = LoggerFactory.getLogger(RouteCache.class);

    // Cached routes expire even if Redis is not restarted.
    private static final Duration TTL = Duration.ofMinutes(15);

    private final StringRedisTemplate redis;
    private final ObjectMapper mapper = new ObjectMapper();

    public RouteCache(StringRedisTemplate redis) {
        this.redis = redis;
    }

    /**
     * Only the optimized cost and graph node IDs are cached.
     * Snap distances are specific to each request and are not cached.
     */
    public record CachedRoute(Double cost, List<Integer> path) {}

    public Optional<CachedRoute> get(
            String key, int start, int end, int nodeCount) {

        final String json;

        try {
            json = redis.opsForValue().get(key);
        } catch (DataAccessException e) {
            log.warn("Redis cache read failed: {}", e.getMessage());
            return Optional.empty();
        }

        if (json == null) {
            return Optional.empty();
        }

        try {
            CachedRoute route = mapper.readValue(json, CachedRoute.class);

            if (!isValid(route, start, end, nodeCount)) {
                log.warn("Ignoring invalid cached route");
                return Optional.empty();
            }

            return Optional.of(new CachedRoute(
                    route.cost(), List.copyOf(route.path())));
        } catch (JacksonException e) {
            log.warn("Ignoring unreadable cached route");
            return Optional.empty();
        }
    }

    public void put(
            String key, CachedRoute route,
            int start, int end, int nodeCount) {

        if (!isValid(route, start, end, nodeCount)) {
            throw new IllegalArgumentException("Invalid route for cache");
        }

        try {
            String json = mapper.writeValueAsString(route);
            redis.opsForValue().set(key, json, TTL);
        } catch (DataAccessException | JacksonException e) {
            // The route was already computed; a cache write failure
            // should not turn it into a failed request.
            log.warn("Redis cache write failed: {}", e.getMessage());
        }
    }

    private boolean isValid(
            CachedRoute route, int start, int end, int nodeCount) {

        if (nodeCount <= 0
                || start < 0 || start >= nodeCount
                || end < 0 || end >= nodeCount
                || route == null
                || route.cost() == null
                || !Double.isFinite(route.cost())
                || route.cost() < 0
                || route.path() == null
                || route.path().isEmpty()) {
            return false;
        }

        for (Integer node : route.path()) {
            if (node == null || node < 0 || node >= nodeCount) {
                return false;
            }
        }

        return route.path().get(0) == start
                && route.path().get(route.path().size() - 1) == end;
    }
}