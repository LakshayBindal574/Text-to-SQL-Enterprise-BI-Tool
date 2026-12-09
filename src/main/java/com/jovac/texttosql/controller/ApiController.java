package com.jovac.texttosql.controller;

import com.jovac.texttosql.model.QueryRequest;
import com.jovac.texttosql.model.QueryResult;
import com.jovac.texttosql.model.TableMetadata;
import com.jovac.texttosql.config.GroqConfig.GroqProperties;
import com.jovac.texttosql.service.QueryService;
import com.jovac.texttosql.service.SchemaService;
import jakarta.validation.Valid;
import java.util.List;
import java.util.Map;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api")
public class ApiController {
    private final SchemaService schemaService;
    private final QueryService queryService;
    private final JdbcTemplate jdbcTemplate;
    private final GroqProperties groqProperties;

    public ApiController(
            SchemaService schemaService,
            QueryService queryService,
            JdbcTemplate jdbcTemplate,
            GroqProperties groqProperties) {
        this.schemaService = schemaService;
        this.queryService = queryService;
        this.jdbcTemplate = jdbcTemplate;
        this.groqProperties = groqProperties;
    }

    @GetMapping("/schema")
    public List<TableMetadata> schema() {
        return schemaService.getSchema();
    }

    @PostMapping("/query")
    public QueryResult query(@Valid @RequestBody QueryRequest request) {
        return queryService.answer(request.question().trim());
    }

    @GetMapping("/health")
    public Map<String, Object> health() {
        jdbcTemplate.queryForObject("SELECT 1", Integer.class);
        return Map.of(
                "status", "ok",
                "database", "connected",
                "groqConfigured", groqProperties.apiKey() != null && !groqProperties.apiKey().isBlank(),
                "model", groqProperties.model());
    }
}