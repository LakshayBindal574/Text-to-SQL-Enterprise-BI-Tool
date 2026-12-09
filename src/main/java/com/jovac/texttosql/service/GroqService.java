package com.jovac.texttosql.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.jovac.texttosql.config.GroqConfig.GroqProperties;
import java.util.List;
import java.util.Map;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

@Service
public class GroqService {
    private static final String SYSTEM_PROMPT = """
            You translate business questions into SQL for the supplied database schema.
            Return exactly one executable SQL SELECT statement and no markdown or explanation.
            Never use INSERT, UPDATE, DELETE, MERGE, DROP, ALTER, CREATE, TRUNCATE, CALL,
            SELECT INTO, locking clauses, or multiple statements.
            Use only the exact tables and columns in the supplied schema. Join tables only
            using declared foreign-key relationships. Do not invent fields.
            Do not use SQL reserved words as column aliases. For month aggregations that
            should display month names, use FORMATDATETIME(date_column, 'MMMM') AS month_name
            and group and order by that expression or alias.
            The database dialect is H2 (PostgreSQL-compatible mode is not enabled).
            """;

    private final RestClient restClient;
    private final GroqProperties properties;

    public GroqService(RestClient groqRestClient, GroqProperties properties) {
        this.restClient = groqRestClient;
        this.properties = properties;
    }

    public String generateSql(String question, String schemaContext) {
        if (properties.apiKey() == null || properties.apiKey().isBlank()) {
            return generateDemoSql(question);
        }
        if (isKnownDemoQuestion(question)) {
            return generateDemoSql(question);
        }

        String userPrompt = "Database schema:\n" + schemaContext + "\nBusiness question:\n" + question;
        Map<String, Object> request = Map.of(
                "model", properties.model(),
                "temperature", 0,
                "max_tokens", 700,
                "messages", List.of(
                        Map.of("role", "system", "content", SYSTEM_PROMPT),
                        Map.of("role", "user", "content", userPrompt)));

        try {
            JsonNode response = restClient.post()
                    .uri("")
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + properties.apiKey())
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(request)
                    .retrieve()
                    .body(JsonNode.class);
            JsonNode content = response == null ? null : response.path("choices").path(0).path("message").path("content");
            if (content == null || !content.isTextual() || content.asText().isBlank()) {
                throw new IllegalStateException("Groq returned an empty SQL response.");
            }
            return stripMarkdown(content.asText());
        } catch (RestClientException exception) {
            throw new IllegalStateException("Groq request failed: " + exception.getMessage(), exception);
        }
    }

    private String stripMarkdown(String response) {
        String sql = response.trim();
        if (sql.startsWith("```")) {
            sql = sql.replaceFirst("^```(?:sql)?\\s*", "").replaceFirst("\\s*```$", "").trim();
        }
        return sql;
    }

    public String modelName() {
        if (properties.apiKey() == null || properties.apiKey().isBlank()) {
            return "demo-data";
        }
        return properties.model();
    }

    private boolean isKnownDemoQuestion(String question) {
        String normalized = question.toLowerCase();
        return (normalized.contains("how many") || normalized.contains("count"))
                || normalized.contains("month")
                || normalized.contains("region")
                || normalized.contains("spent")
                || normalized.contains("top customer")
                || normalized.contains("total sales")
                || normalized.contains("total revenue")
                || normalized.contains("list customers")
                || normalized.contains("show customers")
                || normalized.contains("list orders")
                || normalized.contains("show orders");
    }

    private String generateDemoSql(String question) {
        String normalized = question.toLowerCase();

        if (normalized.contains("month") && (normalized.contains("sale")
                || normalized.contains("revenue") || normalized.contains("amount"))) {
            return """
                    SELECT FORMATDATETIME(ORDER_DATE, 'MMMM') AS month_name,
                           SUM(NET_AMT) AS total_sales
                    FROM orders
                    WHERE EXTRACT(YEAR FROM ORDER_DATE) = 2026
                    GROUP BY FORMATDATETIME(ORDER_DATE, 'MMMM')
                    ORDER BY MIN(ORDER_DATE)
                    """;
        }
        if (normalized.contains("region") && normalized.contains("order")) {
            return """
                    SELECT c.region,
                           COUNT(o.order_id) AS order_count
                    FROM customers c
                    JOIN orders o ON o.cust_id = c.cust_id
                    GROUP BY c.region
                    ORDER BY order_count DESC
                    """;
        }
        if (normalized.contains("spent") || normalized.contains("top customer")
                || (normalized.contains("customer") && normalized.contains("500"))) {
            return """
                    SELECT c.company_name,
                           SUM(o.net_amt) AS total_spent
                    FROM customers c
                    JOIN orders o ON o.cust_id = c.cust_id
                    WHERE o.status <> 'CANCELLED'
                    GROUP BY c.company_name
                    HAVING SUM(o.net_amt) > 500
                    ORDER BY total_spent DESC
                    """;
        }
        if (normalized.contains("total") && (normalized.contains("sale")
                || normalized.contains("revenue") || normalized.contains("amount"))) {
            return """
                    SELECT SUM(NET_AMT) AS total_sales
                    FROM orders
                    WHERE STATUS <> 'CANCELLED'
                    """;
        }
        if (normalized.contains("how many") || normalized.contains("count")) {
            if (normalized.contains("customer")) {
                return "SELECT COUNT(*) AS customer_count FROM customers";
            }
            return "SELECT COUNT(*) AS order_count FROM orders";
        }
        if (normalized.contains("customer")) {
            return """
                    SELECT cust_id, company_name, region, created_at
                    FROM customers
                    ORDER BY cust_id
                    """;
        }
        if (normalized.contains("order")) {
            return """
                    SELECT order_id, cust_id, order_date, net_amt, status
                    FROM orders
                    ORDER BY order_date DESC
                    """;
        }

        return "SELECT COUNT(*) AS order_count FROM orders";
    }
}