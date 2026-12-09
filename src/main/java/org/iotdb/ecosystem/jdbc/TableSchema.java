package org.iotdb.ecosystem.jdbc;

import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;

public record TableSchema(String name, List<TableColumn> columns) {
    public TableSchema {
        SqlNames.requireTable(name);
        Objects.requireNonNull(columns, "columns");
        if (columns.isEmpty()) {
            throw new IllegalArgumentException("A table needs at least one data column");
        }
        columns = List.copyOf(columns);
        Set<String> names = new HashSet<>();
        for (TableColumn column : columns) {
            if (column == null) {
                throw new IllegalArgumentException("Table columns cannot contain null");
            }
            String normalized = column.name().toLowerCase(Locale.ROOT);
            if (normalized.equals("time") || !names.add(normalized)) {
                throw new IllegalArgumentException("Table column names must be unique and cannot use time");
            }
        }
    }

    public TableColumn column(String name) {
        return columns.stream()
                .filter(column -> column.name().equalsIgnoreCase(name))
                .findFirst()
                .orElse(null);
    }
}
