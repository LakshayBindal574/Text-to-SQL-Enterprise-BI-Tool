package com.jovac.texttosql.service;

import com.jovac.texttosql.model.ColumnMetadata;
import com.jovac.texttosql.model.ForeignKeyMetadata;
import com.jovac.texttosql.model.TableMetadata;
import java.sql.DatabaseMetaData;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import javax.sql.DataSource;
import org.springframework.stereotype.Service;

@Service
public class SchemaService {
    private final DataSource dataSource;

    public SchemaService(DataSource dataSource) {
        this.dataSource = dataSource;
    }

    public List<TableMetadata> getSchema() {
        try (var connection = dataSource.getConnection()) {
            DatabaseMetaData metadata = connection.getMetaData();
            Map<String, List<ColumnMetadata>> columnsByTable = new LinkedHashMap<>();
            Map<String, List<ForeignKeyMetadata>> foreignKeysByTable = new LinkedHashMap<>();

            try (ResultSet tables = metadata.getTables(connection.getCatalog(), "PUBLIC", "%", new String[]{"TABLE"})) {
                while (tables.next()) {
                    String tableName = tables.getString("TABLE_NAME");
                    columnsByTable.put(tableName, new ArrayList<>());
                    foreignKeysByTable.put(tableName, new ArrayList<>());
                }
            }

            for (String tableName : columnsByTable.keySet()) {
                Map<String, Boolean> primaryKeyColumns = new LinkedHashMap<>();
                try (ResultSet primaryKeys = metadata.getPrimaryKeys(connection.getCatalog(), "PUBLIC", tableName)) {
                    while (primaryKeys.next()) {
                        primaryKeyColumns.put(primaryKeys.getString("COLUMN_NAME"), true);
                    }
                }
                try (ResultSet columns = metadata.getColumns(connection.getCatalog(), "PUBLIC", tableName, "%")) {
                    while (columns.next()) {
                        String columnName = columns.getString("COLUMN_NAME");
                        columnsByTable.get(tableName).add(new ColumnMetadata(
                                columnName,
                                columns.getString("TYPE_NAME"),
                                columns.getInt("NULLABLE") == DatabaseMetaData.columnNullable,
                                primaryKeyColumns.containsKey(columnName)));
                    }
                }
                try (ResultSet foreignKeys = metadata.getImportedKeys(connection.getCatalog(), "PUBLIC", tableName)) {
                    while (foreignKeys.next()) {
                        foreignKeysByTable.get(tableName).add(new ForeignKeyMetadata(
                                foreignKeys.getString("FKCOLUMN_NAME"),
                                foreignKeys.getString("PKTABLE_NAME"),
                                foreignKeys.getString("PKCOLUMN_NAME")));
                    }
                }
            }

            return columnsByTable.entrySet().stream()
                    .map(entry -> new TableMetadata(
                            entry.getKey(),
                            List.copyOf(entry.getValue()),
                            List.copyOf(foreignKeysByTable.get(entry.getKey()))))
                    .toList();
        } catch (SQLException exception) {
            throw new IllegalStateException("Could not read database schema.", exception);
        }
    }

    public String asPromptContext() {
        StringBuilder context = new StringBuilder();
        for (TableMetadata table : getSchema()) {
            context.append("Table ").append(table.name()).append(":\n");
            for (ColumnMetadata column : table.columns()) {
                context.append("  ").append(column.name()).append(' ').append(column.type());
                if (column.primaryKey()) {
                    context.append(" PRIMARY KEY");
                }
                if (!column.nullable()) {
                    context.append(" NOT NULL");
                }
                context.append('\n');
            }
            for (ForeignKeyMetadata foreignKey : table.foreignKeys()) {
                context.append("  FOREIGN KEY (")
                        .append(foreignKey.column())
                        .append(") REFERENCES ")
                        .append(foreignKey.referencedTable())
                        .append('(')
                        .append(foreignKey.referencedColumn())
                        .append(")\n");
            }
        }
        return context.toString();
    }
}