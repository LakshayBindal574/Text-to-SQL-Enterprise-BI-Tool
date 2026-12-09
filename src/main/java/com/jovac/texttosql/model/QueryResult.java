package com.jovac.texttosql.model;

import java.util.List;
import java.util.Map;

public record QueryResult(
        String question,
        String sql,
        List<String> columns,
        List<Map<String, Object>> rows,
        int rowCount,
        boolean truncated,
        String model) {
}