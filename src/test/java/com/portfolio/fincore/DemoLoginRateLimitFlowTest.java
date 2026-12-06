package com.portfolio.fincore;

import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Clock;
import java.time.Instant;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:fincore-rate-limit;MODE=PostgreSQL;DB_CLOSE_DELAY=-1;DATABASE_TO_LOWER=TRUE",
        "logging.level.root=OFF",
        "logging.level.com.portfolio.fincore=OFF"
})
@AutoConfigureMockMvc
@ActiveProfiles("test")
class DemoLoginRateLimitFlowTest {
    @Autowired
    private MockMvc mvc;

    @MockitoBean
    private Clock clock;

    @Test
    void twentyAttemptsPassThenAdmissionResetsAfterOneMinute() throws Exception {
        long start = Instant.parse("2026-12-06T12:00:00.500Z").toEpochMilli();
        when(clock.millis()).thenReturn(start);
        for (int attempt = 0; attempt < 20; attempt++) {
            login("127.0.0.10", "customer-avery").andExpect(status().isOk());
        }

        login("127.0.0.10", "unknown-profile")
                .andExpect(status().isTooManyRequests())
                .andExpect(header().string("Retry-After", "60"))
                .andExpect(header().string("Cache-Control", "no-store"))
                .andExpect(jsonPath("$.code").value("RATE_LIMITED"));
        login("127.0.0.11", "customer-avery").andExpect(status().isOk());

        when(clock.millis()).thenReturn(start + 59_999);
        login("127.0.0.10", "customer-riley")
                .andExpect(status().isTooManyRequests())
                .andExpect(header().string("Retry-After", "1"));
        when(clock.millis()).thenReturn(start + 60_000);
        login("127.0.0.10", "customer-riley").andExpect(status().isOk());
    }

    private ResultActions login(String address, String profile) throws Exception {
        return mvc.perform(post("/api/v1/auth/demo-login").with(csrf().asHeader())
                .header("Host", "localhost")
                .header("X-Forwarded-For", profile.equals("customer-avery") ? "192.0.2.1" : "192.0.2.2")
                .with(request -> {
                    request.setRemoteAddr(address);
                    return request;
                })
                .contentType("application/json")
                .content("{\"demoAccount\":\"" + profile + "\"}"));
    }
}
