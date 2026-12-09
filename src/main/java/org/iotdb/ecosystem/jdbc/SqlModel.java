package org.iotdb.ecosystem.jdbc;

public enum SqlModel {
    TREE("tree"),
    TABLE("table");

    private final String dialect;

    SqlModel(String dialect) {
        this.dialect = dialect;
    }

    public String dialect() {
        return dialect;
    }
}
