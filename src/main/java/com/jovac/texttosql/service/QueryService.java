package com.jovac.texttosql.service;

import com.jovac.texttosql.model.QueryResult;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import javax.sql.DataSource;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

@Service
public class QueryService {
    private final SchemaService schemaService;
    private final GroqService groqService;
    private final SqlSafetyService sqlSafetyService;
    private final DataSource dataSource;
    private final int maxRows;

    public QueryService(
            SchemaService schemaService,
            GroqService groqService,
            SqlSafetyService sqlSafetyService,
            DataSource dataSource,
            @Value("${app.query.max-rows:200}") int maxRows) {
        this.schemaService = schemaService;
        this.groqService = groqService;
        this.sqlSafetyService = sqlSafetyService;
        this.dataSource = dataSource;
        this.maxRows = maxRows;
    }

    public QueryResult answer(String question) {
        String generated = groqService.generateSql(question, schemaService.asPromptContext());
        String safeSql = sqlSafetyService.requireSafeReadQuery(generated);
        return execute(question, safeSql);
    }

    private QueryResult execute(String question, String sql) {
        try (var connection = dataSource.getConnection();
                var statement = connection.prepareStatement(sql)) {
            connection.setReadOnly(true);
            statement.setQueryTimeout(15);
            statement.setMaxRows(maxRows + 1);
            try (ResultSet resultSet = statement.executeQuery()) {
                int columnCount = resultSet.getMetaData().getColumnCount();
                List<String> columns = new ArrayList<>(columnCount);
                for (int index = 1; index <= columnCount; index++) {
                    columns.add(resultSet.getMetaData().getColumnLabel(index));
                }

                List<Map<String, Object>> rows = new ArrayList<>();
                boolean truncated = false;
                while (resultSet.next()) {
                    if (rows.size() == maxRows) {
                        truncated = true;
                        break;
                    }
                    Map<String, Object> row = new LinkedHashMap<>();
                    for (int index = 1; index <= columnCount; index++) {
                        row.put(columns.get(index - 1), resultSet.getObject(index));
                    }
                    rows.add(row);
                }
                return new QueryResult(
                        question, sql, columns, rows, rows.size(), truncated, groqService.modelName());
            }
        } catch (SQLException exception) {
            throw new IllegalStateException("The generated read query could not be executed: "
                    + exception.getMessage(), exception);
        }
    }
}