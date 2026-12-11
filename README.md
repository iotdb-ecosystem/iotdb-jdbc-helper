# JDBC Helper

A small Java 17 library for building model-specific JDBC statements and executing parameterized updates or streaming queries.

## Features

- Explicit `TREE` and `TABLE` modes with different schema and insert shapes.
- Validated, conservative identifiers for paths, tables, and columns.
- Prepared-statement parameters for timestamp and row values.
- Row-by-row result mapping without collecting the full result set.
- Clear ownership: executor methods close statements and result sets, but never close the caller's connection.

## Install locally

```shell
mvn install
```

Add the published artifact to a Maven project:

```xml
<dependency>
  <groupId>org.iotdb.ecosystem</groupId>
  <artifactId>iotdb-jdbc-helper</artifactId>
  <version>1.0.0</version>
</dependency>
```

Add the JDBC driver separately and provide connection details through the host application's configuration or secret provider.

## Tree model

```java
SqlHelper sql = new SqlHelper(SqlModel.TREE);
SqlStatement schema = sql.createTimeseries(
    "root.example.sensor.temperature", DataType.FLOAT, Encoding.GORILLA);
SqlStatement insert = sql.insertTree(
    "root.example.sensor", System.currentTimeMillis(), Map.of("temperature", 21.5f));

JdbcSqlExecutor.update(connection, schema);
JdbcSqlExecutor.update(connection, insert);
```

Tree paths use the `root.database.device.measurement` form. Tree schema and insert methods reject identifiers outside the restricted path format.

## Table model

```java
TableSchema schema = new TableSchema("measurements", List.of(
    new TableColumn("site", DataType.STRING, TableColumn.Role.TAG),
    new TableColumn("temperature", DataType.FLOAT, TableColumn.Role.FIELD)));
SqlHelper sql = new SqlHelper(SqlModel.TABLE);

JdbcSqlExecutor.update(connection, sql.createTable(schema));
JdbcSqlExecutor.update(connection, sql.insertTable(
    schema, System.currentTimeMillis(), Map.of("site", "west", "temperature", 21.5f)));
```

Table schemas mark each data column as `TAG`, `ATTRIBUTE`, or `FIELD`; the timestamp is emitted as the model's implicit `time` column. Select the matching server SQL dialect on the JDBC connection before executing generated statements.

## Streaming query

```java
SqlStatement query = new SqlStatement(
    "SELECT time, temperature FROM measurements WHERE time >= ?",
    List.of(startTime));
JdbcSqlExecutor.query(connection, query,
    (resultSet, rowNumber) -> resultSet.getFloat("temperature"),
    temperature -> consume(temperature));
```

Use the callback to process results incrementally. SQL values are bound as parameters; identifiers are validated and emitted without quoting. Review identifiers and statements against the connected server version before use.

## Provenance

This project is the Apache IoTDB counterpart of [`yz4322gly/TDengineUtil`](https://github.com/yz4322gly/TDengineUtil), a TDengine connector integration. The upstream repository publishes no reusable license, so this is an independent implementation written for Apache IoTDB and referenced for scope and behaviour only; no upstream code is included.
