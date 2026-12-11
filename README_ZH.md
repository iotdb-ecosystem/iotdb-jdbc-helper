# JDBC 辅助库

一个面向 Java 17 的小型库，用于按数据模型生成 JDBC SQL，并执行参数化更新或流式查询。

## 功能

- 显式区分 `TREE` 与 `TABLE` 模式，分别生成建模和写入语句。
- 对路径、表名和列名执行保守的标识符校验。
- 时间戳与行数据通过预编译语句参数绑定。
- 逐行映射查询结果，避免将完整结果集一次性载入内存。
- 执行器负责关闭语句和结果集，但不关闭调用方传入的连接。

## 本地安装

```shell
mvn install
```

在 Maven 项目中添加依赖：

```xml
<dependency>
  <groupId>org.iotdb.ecosystem</groupId>
  <artifactId>iotdb-jdbc-helper</artifactId>
  <version>1.0.0</version>
</dependency>
```

请单独添加 JDBC 驱动，并通过宿主应用配置或密钥提供方管理连接信息。

## 树模型

```java
SqlHelper sql = new SqlHelper(SqlModel.TREE);
SqlStatement schema = sql.createTimeseries(
    "root.example.sensor.temperature", DataType.FLOAT, Encoding.GORILLA);
SqlStatement insert = sql.insertTree(
    "root.example.sensor", System.currentTimeMillis(), Map.of("temperature", 21.5f));

JdbcSqlExecutor.update(connection, schema);
JdbcSqlExecutor.update(connection, insert);
```

树路径采用 `root.database.device.measurement` 形式；建模和写入方法会拒绝不符合受限路径格式的标识符。

## 表模型

```java
TableSchema schema = new TableSchema("measurements", List.of(
    new TableColumn("site", DataType.STRING, TableColumn.Role.TAG),
    new TableColumn("temperature", DataType.FLOAT, TableColumn.Role.FIELD)));
SqlHelper sql = new SqlHelper(SqlModel.TABLE);

JdbcSqlExecutor.update(connection, sql.createTable(schema));
JdbcSqlExecutor.update(connection, sql.insertTable(
    schema, System.currentTimeMillis(), Map.of("site", "west", "temperature", 21.5f)));
```

表结构为每个数据列指定 `TAG`、`ATTRIBUTE` 或 `FIELD`；时间戳使用模型的隐式 `time` 列。执行生成的语句前，请在 JDBC 连接上选择匹配的 SQL 方言。

## 流式查询

```java
SqlStatement query = new SqlStatement(
    "SELECT time, temperature FROM measurements WHERE time >= ?",
    List.of(startTime));
JdbcSqlExecutor.query(connection, query,
    (resultSet, rowNumber) -> resultSet.getFloat("temperature"),
    temperature -> consume(temperature));
```

使用回调逐行处理结果。SQL 值通过参数绑定；标识符经过校验后不加引号。使用前请根据连接的服务端版本检查标识符和语句。

## 上游来源

本项目是 [`yz4322gly/TDengineUtil`](https://github.com/yz4322gly/TDengineUtil) 的 Apache IoTDB 对应实现，该上游是面向 TDengine 的数据管道集成。上游仓未声明可复用的开源协议，因此本项目是面向 Apache IoTDB 独立编写的实现，仅参考上游的功能范围与行为，不含上游代码。
