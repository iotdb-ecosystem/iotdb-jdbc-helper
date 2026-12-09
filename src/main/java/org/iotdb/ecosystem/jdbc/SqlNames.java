package org.iotdb.ecosystem.jdbc;

import java.util.regex.Pattern;

final class SqlNames {
    private static final Pattern SEGMENT = Pattern.compile("[A-Za-z_][A-Za-z0-9_]*");

    private SqlNames() { }

    static String requireColumn(String value) {
        if (value == null || !SEGMENT.matcher(value).matches()) {
            throw new IllegalArgumentException("Column names must be simple SQL identifiers");
        }
        return value;
    }

    static String requireTable(String value) {
        if (value == null) {
            throw new IllegalArgumentException("Table name is required");
        }
        String[] segments = value.split("\\.", -1);
        if (segments.length < 1 || segments.length > 2) {
            throw new IllegalArgumentException("Table names may have one or two identifier segments");
        }
        for (String segment : segments) {
            requireColumn(segment);
        }
        return value;
    }

    static String requireTreePath(String value, int minimumSegments) {
        if (value == null) {
            throw new IllegalArgumentException("Tree path is required");
        }
        String[] segments = value.split("\\.", -1);
        if (segments.length < minimumSegments || !"root".equals(segments[0])) {
            throw new IllegalArgumentException("Tree paths must start at root and include the required path levels");
        }
        for (String segment : segments) {
            requireColumn(segment);
        }
        return value;
    }
}
