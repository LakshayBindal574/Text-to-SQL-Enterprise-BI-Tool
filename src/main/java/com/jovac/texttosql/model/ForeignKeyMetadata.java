package com.jovac.texttosql.model;

public record ForeignKeyMetadata(String column, String referencedTable, String referencedColumn) {
}