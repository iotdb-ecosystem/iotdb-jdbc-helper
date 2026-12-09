package org.iotdb.ecosystem.jdbc;

import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

public record SqlStatement(String sql, List<Object> parameters) {
    public SqlStatement {
        if (sql == null || sql.isBlank()) {
            throw new IllegalArgumentException("SQL text is required");
        }
        parameters = Collections.unmodifiableList(new ArrayList<>(Objects.requireNonNull(parameters, "parameters")));
    }

    public void bind(PreparedStatement statement) throws SQLException {
        Objects.requireNonNull(statement, "statement");
        for (int index = 0; index < parameters.size(); index++) {
            statement.setObject(index + 1, parameters.get(index));
        }
    }
}
