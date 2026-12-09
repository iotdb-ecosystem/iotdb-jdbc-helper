package org.iotdb.ecosystem.jdbc;

import org.junit.jupiter.api.Test;

import java.lang.reflect.Proxy;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicBoolean;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SqlHelperTest {
    @Test
    void buildsTreeSchemaAndParameterizedInsert() {
        SqlHelper helper = new SqlHelper(SqlModel.TREE);
        SqlStatement schema = helper.createTimeseries("root.demo.device.temperature", DataType.FLOAT, Encoding.GORILLA);
        Map<String, Object> measurements = new LinkedHashMap<>();
        measurements.put("temperature", 21.5f);
        measurements.put("humidity", null);

        SqlStatement insert = helper.insertTree("root.demo.device", 123L, measurements);

        assertEquals("CREATE TIMESERIES root.demo.device.temperature WITH DATATYPE=FLOAT, ENCODING=GORILLA", schema.sql());
        assertEquals("INSERT INTO root.demo.device (timestamp, humidity, temperature) VALUES (?, ?, ?)", insert.sql());
        assertEquals(Arrays.asList(123L, null, 21.5f), insert.parameters());
    }

    @Test
    void buildsTableSchemaAndValidatesInsertColumns() {
        SqlHelper helper = new SqlHelper(SqlModel.TABLE);
        TableSchema schema = new TableSchema("demo.readings", List.of(
                new TableColumn("site", DataType.STRING, TableColumn.Role.TAG),
                new TableColumn("temperature", DataType.FLOAT, TableColumn.Role.FIELD)));

        SqlStatement create = helper.createTable(schema);
        SqlStatement insert = helper.insertTable(schema, 456L, Map.of("temperature", 22.0f, "site", "west"));

        assertEquals("CREATE TABLE demo.readings (site STRING TAG, temperature FLOAT FIELD)", create.sql());
        assertEquals("INSERT INTO demo.readings (time, site, temperature) VALUES (?, ?, ?)", insert.sql());
        assertEquals(List.of(456L, "west", 22.0f), insert.parameters());
        assertThrows(IllegalArgumentException.class,
                () -> helper.insertTable(schema, 1L, Map.of("unknown", 2)));
    }

    @Test
    void rejectsUnsafeNamesInvalidSchemasAndCrossModelOperations() {
        SqlHelper tree = new SqlHelper(SqlModel.TREE);
        SqlHelper table = new SqlHelper(SqlModel.TABLE);
        assertThrows(IllegalArgumentException.class,
                () -> tree.insertTree("root.demo.device;DROP", 1L, Map.of("value", 1)));
        assertThrows(IllegalArgumentException.class,
                () -> tree.createTimeseries("root.demo.value", DataType.FLOAT, Encoding.PLAIN));
        assertThrows(IllegalStateException.class,
                () -> tree.createTable(new TableSchema("readings", List.of(
                        new TableColumn("value", DataType.FLOAT, TableColumn.Role.FIELD)))));
        assertThrows(IllegalArgumentException.class,
                () -> new TableSchema("readings", List.of(
                        new TableColumn("value", DataType.FLOAT, TableColumn.Role.FIELD),
                        new TableColumn("VALUE", DataType.DOUBLE, TableColumn.Role.FIELD))));
        assertThrows(IllegalArgumentException.class,
                () -> new TableColumn("value", DataType.TEXT, TableColumn.Role.FIELD));
        assertThrows(IllegalArgumentException.class, () -> table.insertTable(
                new TableSchema("readings", List.of(new TableColumn("value", DataType.FLOAT, TableColumn.Role.FIELD))),
                1L, Map.of("value; DROP TABLE readings", 1)));
    }

    @Test
    void executesWithBoundParametersAndLeavesConnectionOwnershipToCaller() throws SQLException {
        List<Object> bound = new ArrayList<>();
        AtomicBoolean preparedClosed = new AtomicBoolean();
        AtomicBoolean connectionClosed = new AtomicBoolean();
        PreparedStatement prepared = (PreparedStatement) Proxy.newProxyInstance(
                PreparedStatement.class.getClassLoader(), new Class<?>[]{PreparedStatement.class},
                (proxy, method, args) -> switch (method.getName()) {
                    case "setObject" -> { bound.add(args[1]); yield null; }
                    case "executeUpdate" -> 3;
                    case "close" -> { preparedClosed.set(true); yield null; }
                    case "isClosed" -> preparedClosed.get();
                    default -> defaultValue(method.getReturnType());
                });
        Connection connection = (Connection) Proxy.newProxyInstance(
                Connection.class.getClassLoader(), new Class<?>[]{Connection.class},
                (proxy, method, args) -> switch (method.getName()) {
                    case "prepareStatement" -> prepared;
                    case "close" -> { connectionClosed.set(true); yield null; }
                    case "isClosed" -> connectionClosed.get();
                    default -> defaultValue(method.getReturnType());
                });

        int updated = JdbcSqlExecutor.update(connection,
                new SqlStatement("INSERT INTO root.demo.device (timestamp, value) VALUES (?, ?)", List.of(9L, 4.5)));

        assertEquals(3, updated);
        assertEquals(List.of(9L, 4.5), bound);
        assertTrue(preparedClosed.get());
        assertFalse(connectionClosed.get());
    }

    @Test
    void streamsRowsAndClosesResultResources() throws SQLException {
        AtomicBoolean resultClosed = new AtomicBoolean();
        AtomicBoolean preparedClosed = new AtomicBoolean();
        AtomicBoolean connectionClosed = new AtomicBoolean();
        int[] cursor = {-1};
        long[] rows = {10L, 20L, 30L};
        ResultSet resultSet = (ResultSet) Proxy.newProxyInstance(
                ResultSet.class.getClassLoader(), new Class<?>[]{ResultSet.class},
                (proxy, method, args) -> switch (method.getName()) {
                    case "next" -> ++cursor[0] < rows.length;
                    case "getLong" -> rows[cursor[0]];
                    case "close" -> { resultClosed.set(true); yield null; }
                    case "isClosed" -> resultClosed.get();
                    default -> defaultValue(method.getReturnType());
                });
        PreparedStatement prepared = (PreparedStatement) Proxy.newProxyInstance(
                PreparedStatement.class.getClassLoader(), new Class<?>[]{PreparedStatement.class},
                (proxy, method, args) -> switch (method.getName()) {
                    case "executeQuery" -> resultSet;
                    case "close" -> { preparedClosed.set(true); yield null; }
                    case "isClosed" -> preparedClosed.get();
                    default -> defaultValue(method.getReturnType());
                });
        Connection connection = (Connection) Proxy.newProxyInstance(
                Connection.class.getClassLoader(), new Class<?>[]{Connection.class},
                (proxy, method, args) -> switch (method.getName()) {
                    case "prepareStatement" -> prepared;
                    case "close" -> { connectionClosed.set(true); yield null; }
                    case "isClosed" -> connectionClosed.get();
                    default -> defaultValue(method.getReturnType());
                });
        List<Long> seen = new ArrayList<>();

        JdbcSqlExecutor.query(connection, new SqlStatement("SELECT time FROM readings", List.of()),
                (results, rowNumber) -> results.getLong(1) + rowNumber, seen::add);

        assertEquals(List.of(10L, 21L, 32L), seen);
        assertTrue(resultClosed.get());
        assertTrue(preparedClosed.get());
        assertFalse(connectionClosed.get());
    }

    private static Object defaultValue(Class<?> type) {
        if (!type.isPrimitive() || type == void.class) return null;
        if (type == boolean.class) return false;
        if (type == int.class) return 0;
        if (type == long.class) return 0L;
        if (type == double.class) return 0.0;
        if (type == float.class) return 0.0f;
        if (type == short.class) return (short) 0;
        if (type == byte.class) return (byte) 0;
        if (type == char.class) return '\0';
        return null;
    }
}
