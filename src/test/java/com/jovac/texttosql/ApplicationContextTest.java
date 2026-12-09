package com.jovac.texttosql;

import static org.assertj.core.api.Assertions.assertThat;
import com.jovac.texttosql.config.GroqConfig.GroqProperties;
import com.jovac.texttosql.controller.ApiController;
import com.jovac.texttosql.service.SchemaService;
import com.jovac.texttosql.service.GroqService;
import com.jovac.texttosql.service.QueryService;
import java.time.Duration;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.client.RestClient;

@SpringBootTest
@Import(ApplicationContextTest.TestGroqConfiguration.class)
class ApplicationContextTest {
    @Autowired
    private SchemaService schemaService;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private QueryService queryService;

    @Autowired
    private ApiController apiController;

    @Test
    void startsWithSeededSchemaAndForeignKeyMetadata() {
        assertThat(jdbcTemplate.queryForObject("SELECT COUNT(*) FROM customers", Integer.class)).isEqualTo(5);

        var orders = schemaService.getSchema().stream()
                .filter(table -> table.name().equalsIgnoreCase("ORDERS"))
                .findFirst()
                .orElseThrow();

        assertThat(orders.columns()).anyMatch(column -> column.name().equalsIgnoreCase("NET_AMT"));
        assertThat(orders.foreignKeys())
                .anySatisfy(key -> {
                    assertThat(key.column()).isEqualToIgnoringCase("CUST_ID");
                    assertThat(key.referencedTable()).isEqualToIgnoringCase("CUSTOMERS");
                });
    }

    @Test
    void validatesAndExecutesGeneratedReadQuery() {
        var result = queryService.answer("How many orders are there?");

        assertThat(result.rowCount()).isEqualTo(1);
        assertThat(result.rows().get(0).values()).contains(10L);
    }

    @Test
    void healthReportsDatabaseAndGroqConfigurationWithoutExposingKey() {
        var health = apiController.health();

        assertThat(health).containsEntry("status", "ok");
        assertThat(health).containsEntry("database", "connected");
        assertThat(health.get("groqConfigured")).isInstanceOf(Boolean.class);
        assertThat(health).containsEntry("model", "openai/gpt-oss-20b");
        assertThat(health).doesNotContainKey("apiKey");
    }

    @Test
    void executesMonthlySalesQueryAndReturnsMonthNames() {
        var result = queryService.answer("Show total sales by month in 2026");

        assertThat(result.rowCount()).isEqualTo(5);
        assertThat(result.rows()).extracting(row -> row.get("MONTH_NAME"))
                .containsExactly("January", "February", "March", "April", "May");
        assertThat(result.rows()).allSatisfy(row -> assertThat(row).containsKey("TOTAL_SALES"));
    }

    @TestConfiguration
    static class TestGroqConfiguration {
        @Bean
        @Primary
        GroqService testGroqService() {
            return new GroqService(
                    RestClient.builder().build(),
                    new GroqProperties("", "", "test-model", Duration.ofSeconds(1))) {
                @Override
                public String generateSql(String question, String schemaContext) {
                    if (question.toLowerCase().contains("sales by month")) {
                        return """
                                SELECT FORMATDATETIME(ORDER_DATE, 'MMMM') AS month_name,
                                       SUM(NET_AMT) AS total_sales
                                FROM orders
                                WHERE EXTRACT(YEAR FROM ORDER_DATE) = 2026
                                GROUP BY FORMATDATETIME(ORDER_DATE, 'MMMM')
                                ORDER BY MIN(ORDER_DATE)
                                """;
                    }
                    return "SELECT COUNT(*) AS order_count FROM orders";
                }
            };
        }
    }
}
