package com.briefready;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.client.RestClient;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class BriefReadyApplicationTests {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private RestClient restClient;

    @Autowired
    private RestClient.Builder restClientBuilder;

    @Test
    void contextLoadsWithRestClientBeans() {
        assertThat(restClient).isNotNull();
        assertThat(restClientBuilder).isNotNull();
    }

    @Test
    void healthReportsLiveModeStatusWhenGeminiProviderIsActive() throws Exception {
        mockMvc.perform(get("/api/v1/health"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.aiMode").value("LIVE_UNCONFIGURED"));
    }

    @Test
    void openApiDocsEndpointIsAvailable() throws Exception {
        mockMvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.openapi").exists())
                .andExpect(jsonPath("$.info.title").value("BriefReady API"));
    }

    @Test
    void unknownRouteReturnsStandardizedNotFoundError() throws Exception {
        mockMvc.perform(get("/api/v1/does-not-exist"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.error").value("Not Found"))
                .andExpect(jsonPath("$.path").value("/api/v1/does-not-exist"))
                .andExpect(jsonPath("$.timestamp").exists());
    }
}
