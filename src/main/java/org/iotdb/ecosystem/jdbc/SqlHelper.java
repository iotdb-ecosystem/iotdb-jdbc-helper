package org.iotdb.ecosystem.jdbc;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

public final class SqlHelper {
    private final SqlModel model;

    public SqlHelper(SqlModel model) {
        this.model = Objects.requireNonNull(model, "model");
    }

    public SqlModel model() {
        return model;
    }

    public SqlStatement createTimeseries(String fullPath, DataType type, Encoding encoding) {
        requireModel(SqlModel.TREE);
        String path = SqlNames.requireTreePath(fullPath, 4);
        Objects.requireNonNull(type, "type");
        Objects.requireNonNull(encoding, "encoding");
        if (type == DataType.STRING || type == DataType.TIMESTAMP) {
            throw new IllegalArgumentException("Tree timeseries types must be BOOLEAN, INT32, INT64, FLOAT, DOUBLE, or TEXT");
        }
        return new SqlStatement("CREATE TIMESERIES " + path + " WITH DATATYPE=" + type + ", ENCODING=" + encoding, List.of());
    }

    public SqlStatement createTable(TableSchema schema) {
        requireModel(SqlModel.TABLE);
        Objects.requireNonNull(schema, "schema");
        String definitions = schema.columns().stream()
                .map(column -> column.name() + " " + column.type() + " " + column.role())
                .collect(Collectors.joining(", "));
        return new SqlStatement("CREATE TABLE " + schema.name() + " (" + definitions + ")", List.of());
    }

    public SqlStatement insertTree(String devicePath, long timestamp, Map<String, ?> measurements) {
        requireModel(SqlModel.TREE);
        String device = SqlNames.requireTreePath(devicePath, 3);
        List<Map.Entry<String, ?>> entries = orderedEntries(measurements);
        String columns = entries.stream().map(entry -> SqlNames.requireColumn(entry.getKey())).collect(Collectors.joining(", "));
        String placeholders = placeholders(entries.size() + 1);
        List<Object> parameters = new ArrayList<>(entries.size() + 1);
        parameters.add(timestamp);
        entries.forEach(entry -> parameters.add(entry.getValue()));
        return new SqlStatement("INSERT INTO " + device + " (timestamp, " + columns + ") VALUES (" + placeholders + ")", parameters);
    }

    public SqlStatement insertTable(TableSchema schema, long timestamp, Map<String, ?> values) {
        requireModel(SqlModel.TABLE);
        Objects.requireNonNull(schema, "schema");
        List<Map.Entry<String, ?>> entries = orderedEntries(values);
        for (Map.Entry<String, ?> entry : entries) {
            SqlNames.requireColumn(entry.getKey());
            if (schema.column(entry.getKey()) == null) {
                throw new IllegalArgumentException("Insert column is not present in the table schema: " + entry.getKey());
            }
        }
        String columns = entries.stream().map(Map.Entry::getKey).collect(Collectors.joining(", "));
        String placeholders = placeholders(entries.size() + 1);
        List<Object> parameters = new ArrayList<>(entries.size() + 1);
        parameters.add(timestamp);
        entries.forEach(entry -> parameters.add(entry.getValue()));
        return new SqlStatement("INSERT INTO " + schema.name() + " (time, " + columns + ") VALUES (" + placeholders + ")", parameters);
    }

    private static List<Map.Entry<String, ?>> orderedEntries(Map<String, ?> values) {
        Objects.requireNonNull(values, "values");
        if (values.isEmpty()) {
            throw new IllegalArgumentException("At least one value is required");
        }
        List<Map.Entry<String, ?>> entries = new ArrayList<>(values.entrySet());
        entries.sort(Comparator.comparing(entry -> {
            SqlNames.requireColumn(entry.getKey());
            return entry.getKey();
        }));
        return entries;
    }

    private static String placeholders(int count) {
        return String.join(", ", java.util.Collections.nCopies(count, "?"));
    }

    private void requireModel(SqlModel required) {
        if (model != required) {
            throw new IllegalStateException("This operation requires the " + required.dialect() + " model");
        }
    }
}
