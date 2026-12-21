package org.thementorleague.db;

import org.thementorleague.config.ConfigReader;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.ResultSetMetaData;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Runs SQL for test checks with plain JDBC, so it works with any database that has a JDBC driver:
 * H2, MySQL, PostgreSQL, Oracle, SQL Server. Only the URL in the config and the driver dependency
 * change between them.
 *
 * Every query takes its values as parameters (the ? marks), never joined into the SQL text, so
 * quotes in data cannot break the query and nothing can be injected.
 *
 * Rows come back as maps from lower-case column name to value. Databases differ in the case they
 * report names in, and lower case makes row.get("username") work on all of them.
 */
public final class DatabaseClient implements AutoCloseable {

    private final Connection connection;

    public DatabaseClient(String url, String user, String password) {
        try {
            // JDBC 4 finds the driver on the classpath by itself: no Class.forName needed
            this.connection = DriverManager.getConnection(url, user, password);
        } catch (SQLException e) {
            throw new IllegalStateException("Could not connect to " + url + ": " + e.getMessage(), e);
        }
    }

    /** Connects with db.url, db.user and db.password from the config. */
    public static DatabaseClient fromConfig() {
        return new DatabaseClient(ConfigReader.get("db.url"), ConfigReader.get("db.user"), ConfigReader.get("db.password"));
    }

    /** The first column of the first row, or null if there are no rows. For COUNT, SUM and single values. */
    public Object queryForValue(String sql, Object... params) {
        List<Map<String, Object>> rows = queryForList(sql, params);
        return rows.isEmpty() ? null : rows.get(0).values().iterator().next();
    }

    /** The one row the query returns, or null if it returns none. Fails if it returns more than one. */
    public Map<String, Object> queryForRow(String sql, Object... params) {
        List<Map<String, Object>> rows = queryForList(sql, params);
        if (rows.size() > 1) {
            throw new IllegalStateException("Expected at most one row but got " + rows.size() + " from: " + sql);
        }
        return rows.isEmpty() ? null : rows.get(0);
    }

    /** Every row, in the order the database returns them. Use ORDER BY when the order matters. */
    public List<Map<String, Object>> queryForList(String sql, Object... params) {
        try (PreparedStatement statement = prepare(sql, params);
             ResultSet resultSet = statement.executeQuery()) {
            ResultSetMetaData columns = resultSet.getMetaData();
            List<Map<String, Object>> rows = new ArrayList<>();
            while (resultSet.next()) {
                Map<String, Object> row = new LinkedHashMap<>();
                for (int i = 1; i <= columns.getColumnCount(); i++) { // JDBC counts columns from 1
                    row.put(columns.getColumnLabel(i).toLowerCase(Locale.ROOT), resultSet.getObject(i));
                }
                rows.add(row);
            }
            return rows;
        } catch (SQLException e) {
            throw failure(sql, e);
        }
    }

    /** INSERT, UPDATE or DELETE. Returns the number of rows changed. */
    public int update(String sql, Object... params) {
        try (PreparedStatement statement = prepare(sql, params)) {
            return statement.executeUpdate();
        } catch (SQLException e) {
            throw failure(sql, e);
        }
    }

    /** The underlying connection, for transactions and anything this class does not cover. */
    public Connection connection() {
        return connection;
    }

    @Override
    public void close() {
        try {
            connection.close();
        } catch (SQLException e) {
            throw new IllegalStateException("Could not close the database connection", e);
        }
    }

    private PreparedStatement prepare(String sql, Object... params) throws SQLException {
        PreparedStatement statement = connection.prepareStatement(sql);
        try {
            for (int i = 0; i < params.length; i++) {
                statement.setObject(i + 1, params[i]); // parameters are also counted from 1
            }
            return statement;
        } catch (SQLException e) {
            statement.close();
            throw e;
        }
    }

    private static IllegalStateException failure(String sql, SQLException e) {
        return new IllegalStateException("SQL failed (" + e.getSQLState() + "): " + e.getMessage() + "\nSQL: " + sql, e);
    }
}
