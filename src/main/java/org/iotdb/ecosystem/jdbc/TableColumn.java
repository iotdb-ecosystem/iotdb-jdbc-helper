package org.iotdb.ecosystem.jdbc;

import java.util.Objects;

public record TableColumn(String name, DataType type, Role role) {
    public TableColumn {
        SqlNames.requireColumn(name);
        Objects.requireNonNull(type, "type");
        Objects.requireNonNull(role, "role");
        if (type == DataType.TEXT) {
            throw new IllegalArgumentException("Table columns use STRING rather than TEXT");
        }
    }

    public enum Role {
        TAG,
        ATTRIBUTE,
        FIELD
    }
}
