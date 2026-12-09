package org.iotdb.ecosystem.jdbc;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.Objects;
import java.util.function.Consumer;

public final class JdbcSqlExecutor {
    private JdbcSqlExecutor() { }

    public static int update(Connection connection, SqlStatement statement) throws SQLException {
        Objects.requireNonNull(connection, "connection");
        Objects.requireNonNull(statement, "statement");
        try (PreparedStatement prepared = connection.prepareStatement(statement.sql())) {
            statement.bind(prepared);
            return prepared.executeUpdate();
        }
    }

    public static <T> void query(Connection connection, SqlStatement statement,
                                 RowMapper<T> mapper, Consumer<? super T> rowConsumer) throws SQLException {
        Objects.requireNonNull(connection, "connection");
        Objects.requireNonNull(statement, "statement");
        Objects.requireNonNull(mapper, "mapper");
        Objects.requireNonNull(rowConsumer, "rowConsumer");
        try (PreparedStatement prepared = connection.prepareStatement(statement.sql())) {
            statement.bind(prepared);
            try (ResultSet results = prepared.executeQuery()) {
                int rowNumber = 0;
                while (results.next()) {
                    rowConsumer.accept(mapper.mapRow(results, rowNumber++));
                }
            }
        }
    }
}
