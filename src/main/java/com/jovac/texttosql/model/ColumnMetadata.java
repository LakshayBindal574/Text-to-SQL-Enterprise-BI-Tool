package com.jovac.texttosql.model;

public record ColumnMetadata(String name, String type, boolean nullable, boolean primaryKey) {
}