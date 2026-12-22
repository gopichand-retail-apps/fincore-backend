package com.portfolio.fincore.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;

import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.FilterChain;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

class HostHeaderFilterTest {
    @ParameterizedTest
    @ValueSource(strings = {"*", "http://example.test", "example.test:443", "valid.test,,another.test", "a..test"})
    void invalidAllowedHostsFailStartup(String setting) {
        new ApplicationContextRunner().withUserConfiguration(HostHeaderFilter.class)
                .withBean(ObjectMapper.class, ObjectMapper::new)
                .withPropertyValues("FINCORE_ALLOWED_HOSTS=" + setting)
                .run(context -> assertThat(context.getStartupFailure())
                        .hasRootCauseInstanceOf(IllegalArgumentException.class)
                        .hasStackTraceContaining("FINCORE_ALLOWED_HOSTS must be a list of hostnames without ports"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "localhost@bank.example", "localhost, bank.example", "localhost:65536", "duplicate"})
    void malformedOrMissingAuthoritiesNeverReachTheChain(String authority) throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/health");
        if (!authority.isEmpty()) request.addHeader("Host", authority);
        if (authority.equals("duplicate")) {
            request.removeHeader("Host");
            request.addHeader("Host", "localhost");
            request.addHeader("Host", "localhost");
        }
        request.addHeader("X-Forwarded-Host", "localhost");
        MockHttpServletResponse response = new MockHttpServletResponse();
        FilterChain chain = mock(FilterChain.class);
        new HostHeaderFilter(new ObjectMapper(), "").doFilter(request, response, chain);
        assertEquals(421, response.getStatus());
        verifyNoInteractions(chain);
    }
}
