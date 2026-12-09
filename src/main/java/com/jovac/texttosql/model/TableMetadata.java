package com.jovac.texttosql.model;

import java.util.List;

public record TableMetadata(String name, List<ColumnMetadata> columns, List<ForeignKeyMetadata> foreignKeys) {
}