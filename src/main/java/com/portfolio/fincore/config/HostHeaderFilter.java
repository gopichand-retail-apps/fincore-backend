package com.portfolio.fincore.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.HashSet;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
final class HostHeaderFilter extends OncePerRequestFilter {
    private static final int MISDIRECTED_REQUEST = 421;
    private static final int MAX_HOSTNAME_LENGTH = 253;
    private static final String LABEL = "[A-Za-z0-9](?:[A-Za-z0-9-]{0,61}[A-Za-z0-9])?";
    private static final String HOSTNAME = LABEL + "(?:\\." + LABEL + ")*|\\[::1\\]";
    private static final Pattern CONFIGURED_HOST = Pattern.compile(HOSTNAME);
    private static final Pattern AUTHORITY = Pattern.compile("(" + HOSTNAME + ")(?::([0-9]{1,5}))?");

    private final Set<String> allowedHosts;
    private final ObjectMapper mapper;

    HostHeaderFilter(ObjectMapper mapper, @Value("${FINCORE_ALLOWED_HOSTS:}") String configuredHosts) {
        this.mapper = mapper;
        Set<String> hosts = new HashSet<>(Set.of("127.0.0.1", "localhost", "[::1]"));
        if (!configuredHosts.isBlank()) {
            for (String field : configuredHosts.split(",", -1)) {
                String host = field.trim();
                if (host.length() > MAX_HOSTNAME_LENGTH || !CONFIGURED_HOST.matcher(host).matches()) {
                    throw new IllegalArgumentException(
                            "FINCORE_ALLOWED_HOSTS must be a list of hostnames without ports");
                }
                hosts.add(host.toLowerCase(Locale.ROOT));
            }
        }
        allowedHosts = Set.copyOf(hosts);
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        if (allowsHost(request)) {
            chain.doFilter(request, response);
            return;
        }
        response.setStatus(MISDIRECTED_REQUEST);
        response.setHeader(HttpHeaders.CACHE_CONTROL, "no-store");
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        mapper.writeValue(response.getOutputStream(), Map.of("code", "HOST_NOT_ALLOWED"));
    }

    private boolean allowsHost(HttpServletRequest request) {
        var headers = request.getHeaders(HttpHeaders.HOST);
        if (!headers.hasMoreElements()) return false;
        String authority = headers.nextElement();
        if (headers.hasMoreElements() || authority.length() > MAX_HOSTNAME_LENGTH + 6) return false;
        var hostAndPort = AUTHORITY.matcher(authority);
        if (!hostAndPort.matches()) return false;
        String port = hostAndPort.group(2);
        return (port == null || Integer.parseInt(port) <= 65_535)
                && allowedHosts.contains(hostAndPort.group(1).toLowerCase(Locale.ROOT));
    }
}
