package com.nabin.bankingwallet.security;

import jakarta.servlet.ServletException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import java.io.IOException;
import java.time.Duration;

import static org.assertj.core.api.Assertions.assertThat;

class RateLimitFilterTest {

    private RateLimitFilter filter;

    @BeforeEach
    void setUp() {
        // 2 auth requests / minute, 3 global requests / minute
        filter = new RateLimitFilter(2, Duration.ofMinutes(1), 3, Duration.ofMinutes(1));
    }

    @Test
    void allowsRequestsWithinAuthLimit() throws ServletException, IOException {
        assertThat(invoke("/api/v1/auth/login", "10.0.0.1").getStatus()).isEqualTo(200);
        assertThat(invoke("/api/v1/auth/login", "10.0.0.1").getStatus()).isEqualTo(200);
    }

    @Test
    void blocksAuthRequestsOverTheLimit() throws ServletException, IOException {
        invoke("/api/v1/auth/login", "10.0.0.1");
        invoke("/api/v1/auth/login", "10.0.0.1");

        MockHttpServletResponse third = invoke("/api/v1/auth/login", "10.0.0.1");

        assertThat(third.getStatus()).isEqualTo(429);
        assertThat(third.getContentAsString()).contains("RATE_LIMIT_EXCEEDED");
    }

    @Test
    void limitsAreIndependentPerIpAddress() throws ServletException, IOException {
        invoke("/api/v1/auth/login", "10.0.0.1");
        invoke("/api/v1/auth/login", "10.0.0.1");

        // A different IP gets its own bucket and must not be throttled.
        assertThat(invoke("/api/v1/auth/login", "10.0.0.2").getStatus()).isEqualTo(200);
    }

    @Test
    void nonAuthEndpointsUseTheMoreGenerousLimit() throws ServletException, IOException {
        // Exhaust the auth budget...
        invoke("/api/v1/auth/login", "10.0.0.1");
        invoke("/api/v1/auth/login", "10.0.0.1");
        assertThat(invoke("/api/v1/auth/login", "10.0.0.1").getStatus()).isEqualTo(429);

        // ...but the global budget is separate and larger.
        assertThat(invoke("/api/v1/accounts", "10.0.0.1").getStatus()).isEqualTo(200);
    }

    @Test
    void skipsCorsPreflightRequests() throws ServletException, IOException {
        for (int i = 0; i < 10; i++) {
            MockHttpServletRequest request = new MockHttpServletRequest("OPTIONS", "/api/v1/auth/login");
            request.setRemoteAddr("10.0.0.1");

            MockHttpServletResponse response = new MockHttpServletResponse();
            filter.doFilter(request, response, new MockFilterChain());

            assertThat(response.getStatus()).isEqualTo(200);
        }
    }

    @Test
    void setsRetryAfterHeaderWhenThrottled() throws ServletException, IOException {
        invoke("/api/v1/auth/login", "10.0.0.1");
        invoke("/api/v1/auth/login", "10.0.0.1");

        MockHttpServletResponse blocked = invoke("/api/v1/auth/login", "10.0.0.1");

        assertThat(blocked.getHeader("Retry-After")).isNotNull();
    }

    private MockHttpServletResponse invoke(String path, String remoteIp)
            throws ServletException, IOException {
        MockHttpServletRequest request = new MockHttpServletRequest("POST", path);
        request.setRemoteAddr(remoteIp);

        MockHttpServletResponse response = new MockHttpServletResponse();
        filter.doFilter(request, response, new MockFilterChain());
        return response;
    }
}
