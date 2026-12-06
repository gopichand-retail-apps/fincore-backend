package com.portfolio.fincore.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.portfolio.fincore.service.DemoLoginRateLimiter;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.Map;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.web.servlet.util.matcher.PathPatternRequestMatcher;
import org.springframework.web.filter.OncePerRequestFilter;
import org.springframework.web.servlet.HandlerMapping;

final class DemoLoginRateLimitFilter extends OncePerRequestFilter {
    private static final String LOGIN_PATH = "/api/v1/auth/demo-login";
    private final PathPatternRequestMatcher login =
            PathPatternRequestMatcher.withDefaults().matcher(HttpMethod.POST, LOGIN_PATH);
    private final DemoLoginRateLimiter limiter;
    private final ObjectMapper mapper;

    DemoLoginRateLimitFilter(DemoLoginRateLimiter limiter, ObjectMapper mapper) {
        this.limiter = limiter;
        this.mapper = mapper;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        return !login.matches(request);
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        long retryAfter = limiter.retryAfterSeconds(request.getRemoteAddr());
        if (retryAfter == 0) {
            chain.doFilter(request, response);
            return;
        }

        request.setAttribute(HandlerMapping.BEST_MATCHING_PATTERN_ATTRIBUTE, LOGIN_PATH);
        request.setAttribute(RequestIdFilter.ERROR_CODE_ATTRIBUTE, "RATE_LIMITED");
        response.setStatus(HttpStatus.TOO_MANY_REQUESTS.value());
        response.setHeader(HttpHeaders.RETRY_AFTER, Long.toString(retryAfter));
        response.setHeader(HttpHeaders.CACHE_CONTROL, "no-store");
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        mapper.writeValue(response.getOutputStream(), Map.of("code", "RATE_LIMITED"));
    }
}
