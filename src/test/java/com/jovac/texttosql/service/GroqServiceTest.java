package com.jovac.texttosql.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import com.jovac.texttosql.config.GroqConfig.GroqProperties;
import java.time.Duration;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

class GroqServiceTest {
    private static final String API_URL = "https://api.groq.com/openai/v1/chat/completions";

    @Test
    void sendsPromptToGroqAndExtractsSqlContent() {
        RestClient.Builder builder = RestClient.builder().baseUrl(API_URL);
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        server.expect(requestTo(API_URL))
                .andExpect(method(HttpMethod.POST))
                .andExpect(header(HttpHeaders.AUTHORIZATION, "Bearer test-key"))
                .andRespond(withSuccess(
                        """
                        {"choices":[{"message":{"content":"```sql\\nSELECT COUNT(*) FROM orders;\\n```"}}]}
                        """,
                        MediaType.APPLICATION_JSON));
        GroqService service = new GroqService(
                builder.build(),
                new GroqProperties("test-key", API_URL, "llama-test", Duration.ofSeconds(10)));

        assertThat(service.generateSql("Retrieve all order records", "Table orders: order_id BIGINT"))
                .isEqualTo("SELECT COUNT(*) FROM orders;");
        server.verify();
    }

    @Test
    void returnsAWorkingDemoQueryWhenApiKeyIsMissing() {
        GroqService service = new GroqService(
                RestClient.builder().baseUrl(API_URL).build(),
                new GroqProperties("", API_URL, "llama-test", Duration.ofSeconds(10)));

        assertThat(service.generateSql("How many orders are there?", "Table orders"))
                .isEqualTo("SELECT COUNT(*) AS order_count FROM orders");
        assertThat(service.modelName()).isEqualTo("demo-data");
    }
}
