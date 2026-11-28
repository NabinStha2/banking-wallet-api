package com.nabin.bankingwallet.security;

import io.github.bucket4j.Bucket;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.time.Duration;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * IP-based rate limiting for the public surface of the API.
 *
 * <p>Authentication endpoints get a small allowance because they are the
 * brute-force target; every other endpoint gets a generous one that stops
 * runaway clients without throttling normal browsing.
 *
 * <p>Buckets are keyed per client IP and refilled greedily, so an attacker
 * cannot bank up quota from a quiet period.
 *
 * <p>This filter is instantiated explicitly in {@code SecurityConfig} rather
 * than annotated {@code @Component}. Marking it a component would make Spring
 * Boot auto-register it as a servlet filter on top of the security chain, and
 * every request would burn two tokens.
 */
public class RateLimitFilter extends OncePerRequestFilter {

    private static final String AUTH_PATH_PREFIX = "/api/v1/auth/";

    private final Map<String, Bucket> authBuckets = new ConcurrentHashMap<>();
    private final Map<String, Bucket> globalBuckets = new ConcurrentHashMap<>();

    private final int authCapacity;
    private final Duration authWindow;
    private final int globalCapacity;
    private final Duration globalWindow;

    public RateLimitFilter(int authCapacity,
                           Duration authWindow,
                           int globalCapacity,
                           Duration globalWindow) {
        this.authCapacity = authCapacity;
        this.authWindow = authWindow;
        this.globalCapacity = globalCapacity;
        this.globalWindow = globalWindow;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request,
                                    HttpServletResponse response,
                                    FilterChain filterChain) throws ServletException, IOException {

        // CORS preflight carries no credentials and should not spend quota.
        if ("OPTIONS".equalsIgnoreCase(request.getMethod())) {
            filterChain.doFilter(request, response);
            return;
        }

        boolean authEndpoint = request.getRequestURI().startsWith(AUTH_PATH_PREFIX);
        Bucket bucket = authEndpoint
                ? authBuckets.computeIfAbsent(clientIp(request), k -> newBucket(authCapacity, authWindow))
                : globalBuckets.computeIfAbsent(clientIp(request), k -> newBucket(globalCapacity, globalWindow));

        if (bucket.tryConsume(1)) {
            filterChain.doFilter(request, response);
            return;
        }

        // Tell well-behaved clients how long to wait before retrying.
        response.setHeader("Retry-After", String.valueOf(authorizedToWaitSeconds(bucket)));
        writeTooManyRequests(response, authEndpoint);
    }

    private Bucket newBucket(int capacity, Duration window) {
        return Bucket.builder()
                .addLimit(limit -> limit.capacity(capacity).refillGreedy(capacity, window))
                .build();
    }

    /**
     * Seconds until the bucket refills at least one token. Falls back to the
     * window length if Bucket4j cannot tell us (e.g. a greedy refill).
     */
    private long authorizedToWaitSeconds(Bucket bucket) {
        try {
            var probe = bucket.tryConsumeAndReturnRemaining(0);
            long nanos = probe.getNanosToWaitForRefill();
            return nanos > 0 ? Duration.ofNanos(nanos).toSeconds() : 1;
        } catch (RuntimeException e) {
            return 1;
        }
    }

    private void writeTooManyRequests(HttpServletResponse response, boolean authEndpoint) throws IOException {
        response.setStatus(HttpStatus.TOO_MANY_REQUESTS.value());
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        String message = authEndpoint
                ? "Too many authentication attempts. Try again later."
                : "Too many requests. Try again later.";
        response.getWriter().write(
                "{\"errorCode\":\"RATE_LIMIT_EXCEEDED\",\"message\":\"" + message + "\",\"statusCode\":429}");
    }

    /**
     * Resolves the originating client IP.
     *
     * <p>WARNING: this trusts the X-Forwarded-For header, which any direct
     * client can forge. It is only safe when the app sits behind a proxy that
     * overwrites the header. If the API is ever exposed directly, rate limiting
     * must fall back to request.getRemoteAddr() or an attacker can rotate this
     * header to get a fresh bucket per request.
     */
    private String clientIp(HttpServletRequest request) {
        String forwarded = request.getHeader("X-Forwarded-For");
        if (forwarded != null && !forwarded.isBlank()) {
            return forwarded.split(",")[0].trim();
        }
        String realIp = request.getHeader("X-Real-IP");
        if (realIp != null && !realIp.isBlank()) {
            return realIp.trim();
        }
        return request.getRemoteAddr();
    }
}
