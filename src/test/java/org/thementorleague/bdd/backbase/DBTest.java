package org.thementorleague.bdd.backbase;

import org.thementorleague.config.ConfigReader;
import org.thementorleague.config.User;
import org.thementorleague.db.DatabaseClient;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.DatabaseMetaData;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.ResultSetMetaData;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Database verification with JDBC: connect, run queries and check the results.
 *
 * It uses an H2 database in memory, filled from src/test/resources/db/practice-db.sql, so it runs
 * anywhere with nothing to install. The JDBC code is the same for MySQL, PostgreSQL, Oracle or
 * SQL Server: change db.url in the config and add that database's driver to pom.xml.
 *
 * In a real test the data would come from the application: you act through the UI or API, then
 * check here that the right rows were written. The insert, update and delete sections stand in
 * for that.
 *
 * Run it from the IDE (the green arrow next to main), or with:
 *   ./mvnw -q test-compile exec:java -Dexec.mainClass=org.thementorleague.bdd.backbase.DBTest -Dexec.classpathScope=test
 */
public class DBTest {

    private static int passed;

    public static void main(String[] args) throws SQLException {
        System.out.println("DB Test Start");

        // ------------------------------------------------------------------ Connection
        // The URL says which database and where:
        //   H2 in memory  jdbc:h2:mem:practice
        //   MySQL         jdbc:mysql://localhost:3306/practice
        //   PostgreSQL    jdbc:postgresql://localhost:5432/practice
        //   Oracle        jdbc:oracle:thin:@localhost:1521/XEPDB1
        //   SQL Server    jdbc:sqlserver://localhost:1433;databaseName=practice
        // Credentials come from the config, so passwords can be supplied as TEST_DB_PASSWORD.
        String url = ConfigReader.get("db.url");
        String user = ConfigReader.get("db.user");
        String password = ConfigReader.get("db.password");

        // try-with-resources closes the connection at the end, even when a check fails.
        // An open connection that is never closed holds a database session until it times out.
        try (Connection connection = DriverManager.getConnection(url, user, password)) {
            connectionDetails(connection);
            loadSampleData(connection);

            countAllUsers(connection);
            readOneRow(connection);
            readManyRows(connection);
            handleNullValues(connection);
            noRowsFound(connection);
            readDates(connection);
            aggregates(connection);
            joinAndGroupBy(connection);
            columnNames(connection);

            insertAndVerify(connection);
            batchInsert(connection);
            updateAndVerify(connection);
            deleteAndVerify(connection);
            rollbackTransaction(connection);
            constraintViolation(connection);

            configUsersExistInDatabase(connection);
        }

        // The same kind of checks, shorter, with this framework's wrapper
        withDatabaseClient();

        System.out.println("DB Test Finish: " + passed + " checks passed");
    }

    // ====================================================================== Setup

    /** Information about the database, and a check that the connection works. */
    private static void connectionDetails(Connection connection) throws SQLException {
        DatabaseMetaData database = connection.getMetaData();
        System.out.println("Connected to " + database.getDatabaseProductName() + " " + database.getDatabaseProductVersion());

        // isValid sends a tiny request to the server and waits up to 2 seconds for an answer
        check(connection.isValid(2), "the connection is open and answers");
        // By default every statement is saved as soon as it runs (auto-commit)
        check(connection.getAutoCommit(), "auto-commit is on by default");
    }

    /**
     * Creates the tables and rows from the SQL file. RUNSCRIPT is H2's own command. A real test
     * database already has its tables; you would only add the rows a test needs.
     */
    private static void loadSampleData(Connection connection) throws SQLException {
        // Statement: for fixed SQL with no values from outside. execute() runs any kind of SQL.
        try (Statement statement = connection.createStatement()) {
            statement.execute("RUNSCRIPT FROM 'classpath:db/practice-db.sql'");
        }
        System.out.println("Sample data loaded");
    }

    // ====================================================================== SELECT

    /** A single number: executeQuery returns a ResultSet, a cursor that starts before the first row. */
    private static void countAllUsers(Connection connection) throws SQLException {
        try (Statement statement = connection.createStatement();
             ResultSet resultSet = statement.executeQuery("SELECT COUNT(*) FROM users")) {

            // next() moves to the next row and returns false when there are no more
            check(resultSet.next(), "COUNT returns a row");
            // Columns can be read by position, counted from 1, not 0
            int count = resultSet.getInt(1);
            check(count == 4, "there are 4 users, found " + count);
        }
    }

    /**
     * One row, found with a parameter. PreparedStatement sends the value separately from the SQL,
     * so a value such as O'Brien cannot break the query, and SQL cannot be injected through it.
     * Never build SQL by joining strings: "... WHERE username = '" + name + "'".
     */
    private static void readOneRow(Connection connection) throws SQLException {
        String sql = "SELECT id, username, full_name, role, locked, email FROM users WHERE username = ?";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, "admin");   // the first ? gets "admin"

            try (ResultSet resultSet = statement.executeQuery()) {
                check(resultSet.next(), "the admin user exists");

                // Read each column by name, with the getter that matches its type
                int id = resultSet.getInt("id");
                String fullName = resultSet.getString("full_name");
                String role = resultSet.getString("role");
                boolean locked = resultSet.getBoolean("locked");
                String email = resultSet.getString("email");

                check(id == 1, "admin has id 1");
                check("Admin".equals(fullName), "admin's full name");
                check("Admin".equals(role), "admin's role is Admin, was " + role);
                check(!locked, "admin is not locked");
                check("admin@practice.test".equals(email), "admin's email");

                // username is UNIQUE, so there must not be a second row
                check(!resultSet.next(), "only one admin row");
            }
        }
    }

    /** Several rows: loop with next() and collect the values. */
    private static void readManyRows(Connection connection) throws SQLException {
        String sql = "SELECT username FROM users WHERE role = ? ORDER BY username";
        List<String> learners = new ArrayList<>();
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, "Learner");
            try (ResultSet resultSet = statement.executeQuery()) {
                while (resultSet.next()) {
                    learners.add(resultSet.getString("username"));
                }
            }
        }
        // Without ORDER BY the database may return rows in any order, and the check would be flaky
        check(learners.equals(List.of("locked", "slow", "student")), "the learners, in order: " + learners);
    }

    /** NULL: getString returns null, but getInt and getBoolean return 0 and false, so use wasNull(). */
    private static void handleNullValues(Connection connection) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(
                "SELECT email, locked FROM users WHERE username = ?")) {
            statement.setString(1, "locked");
            try (ResultSet resultSet = statement.executeQuery()) {
                check(resultSet.next(), "the locked user exists");

                String email = resultSet.getString("email");
                check(email == null, "the locked user has no email");
                // wasNull() tells whether the last column read was NULL
                check(resultSet.wasNull(), "wasNull() confirms the NULL");

                check(resultSet.getBoolean("locked"), "the locked user is locked");
            }
        }

        // In SQL, NULL is never equal to anything: use IS NULL, not = NULL
        check(countWhere(connection, "email IS NULL") == 1, "one user has no email");
    }

    /** A query that finds nothing returns an empty ResultSet, not null and not an exception. */
    private static void noRowsFound(Connection connection) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement("SELECT id FROM users WHERE username = ?")) {
            statement.setString(1, "nobody");
            try (ResultSet resultSet = statement.executeQuery()) {
                check(!resultSet.next(), "no row for an unknown user");
            }
        }
    }

    /** Dates: read them as LocalDate, not as strings, so the format cannot get in the way. */
    private static void readDates(Connection connection) throws SQLException {
        String sql = "SELECT enrolled_on FROM enrollments WHERE user_id = ? AND course_id = ?";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setInt(1, 2);
            statement.setInt(2, 2);
            try (ResultSet resultSet = statement.executeQuery()) {
                check(resultSet.next(), "student's Cucumber enrollment exists");
                LocalDate enrolledOn = resultSet.getObject("enrolled_on", LocalDate.class);
                check(enrolledOn.equals(LocalDate.of(2026, 3, 15)), "enrolled on 15 March 2026, was " + enrolledOn);
            }
        }
    }

    /** SUM, AVG, MIN, MAX. Money comes back as BigDecimal: compare with compareTo, not equals. */
    private static void aggregates(Connection connection) throws SQLException {
        try (Statement statement = connection.createStatement();
             ResultSet resultSet = statement.executeQuery(
                     "SELECT SUM(price) AS total, MIN(price) AS cheapest, MAX(price) AS dearest FROM courses")) {
            check(resultSet.next(), "the aggregate query returns a row");

            BigDecimal total = resultSet.getBigDecimal("total");
            // BigDecimal.equals also compares the number of decimals: 119.97 is not equal to 119.970
            check(total.compareTo(new BigDecimal("119.97")) == 0, "all courses cost 119.97 together, was " + total);
            check(resultSet.getBigDecimal("cheapest").compareTo(new BigDecimal("29.99")) == 0, "the cheapest is 29.99");
            check(resultSet.getBigDecimal("dearest").compareTo(new BigDecimal("49.99")) == 0, "the dearest is 49.99");
        }
    }

    /** JOIN rows from several tables, and GROUP BY to count per user. */
    private static void joinAndGroupBy(Connection connection) throws SQLException {
        // LEFT JOIN keeps users with no enrollments, with a count of 0
        String sql = "SELECT u.username, COUNT(e.course_id) AS courses "
                + "FROM users u LEFT JOIN enrollments e ON e.user_id = u.id "
                + "GROUP BY u.username ORDER BY u.username";
        Map<String, Integer> coursesPerUser = new LinkedHashMap<>();
        try (Statement statement = connection.createStatement();
             ResultSet resultSet = statement.executeQuery(sql)) {
            while (resultSet.next()) {
                coursesPerUser.put(resultSet.getString("username"), resultSet.getInt("courses"));
            }
        }
        Map<String, Integer> expected = new LinkedHashMap<>();
        expected.put("admin", 1);
        expected.put("locked", 0);
        expected.put("slow", 1);
        expected.put("student", 2);
        check(coursesPerUser.equals(expected), "courses per user " + coursesPerUser);

        // An INNER JOIN across three tables: which courses is the student taking?
        String titles = "SELECT c.title FROM enrollments e "
                + "JOIN users u ON u.id = e.user_id JOIN courses c ON c.id = e.course_id "
                + "WHERE u.username = ? ORDER BY c.title";
        List<String> studentCourses = new ArrayList<>();
        try (PreparedStatement statement = connection.prepareStatement(titles)) {
            statement.setString(1, "student");
            try (ResultSet resultSet = statement.executeQuery()) {
                while (resultSet.next()) {
                    studentCourses.add(resultSet.getString("title"));
                }
            }
        }
        check(studentCourses.equals(List.of("Cucumber BDD", "Playwright with Java")), "student's courses " + studentCourses);
    }

    /** ResultSetMetaData describes the columns a query returned: useful to check a view or report. */
    private static void columnNames(Connection connection) throws SQLException {
        try (Statement statement = connection.createStatement();
             ResultSet resultSet = statement.executeQuery("SELECT * FROM courses")) {
            ResultSetMetaData columns = resultSet.getMetaData();
            List<String> names = new ArrayList<>();
            for (int i = 1; i <= columns.getColumnCount(); i++) {
                // Databases differ in the case they report names in, so compare in lower case
                names.add(columns.getColumnName(i).toLowerCase());
            }
            check(names.equals(List.of("id", "title", "price")), "courses has the columns " + names);
        }
    }

    // ====================================================================== INSERT, UPDATE, DELETE

    /** executeUpdate returns how many rows changed: check it, then read the row back. */
    private static void insertAndVerify(Connection connection) throws SQLException {
        String sql = "INSERT INTO users (id, username, full_name, role, locked, email) VALUES (?, ?, ?, ?, ?, ?)";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setInt(1, 5);
            statement.setString(2, "newbie");
            statement.setString(3, "New Learner");
            statement.setString(4, "Learner");
            statement.setBoolean(5, false);
            statement.setNull(6, java.sql.Types.VARCHAR);   // write NULL explicitly
            int inserted = statement.executeUpdate();
            check(inserted == 1, "one row inserted");
        }
        check(countWhere(connection, "username = 'newbie' AND email IS NULL") == 1, "the new user is saved as sent");
    }

    /** Batch: send many rows in one round trip instead of one request each. */
    private static void batchInsert(Connection connection) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(
                "INSERT INTO courses (id, title, price) VALUES (?, ?, ?)")) {
            statement.setInt(1, 4);
            statement.setString(2, "Selenium Basics");
            statement.setBigDecimal(3, new BigDecimal("19.99"));
            statement.addBatch();

            statement.setInt(1, 5);
            statement.setString(2, "CI with GitHub Actions");
            statement.setBigDecimal(3, new BigDecimal("24.99"));
            statement.addBatch();

            int[] counts = statement.executeBatch();   // one count per row
            check(counts.length == 2 && counts[0] == 1 && counts[1] == 1, "the batch inserted 2 rows");
        }
        check(count(connection, "courses", "1 = 1") == 5, "there are now 5 courses");
    }

    private static void updateAndVerify(Connection connection) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(
                "UPDATE enrollments SET progress = ? WHERE user_id = ? AND course_id = ?")) {
            statement.setInt(1, 100);
            statement.setInt(2, 2);
            statement.setInt(3, 2);
            check(statement.executeUpdate() == 1, "one enrollment updated");
        }
        check(count(connection, "enrollments", "user_id = 2 AND course_id = 2 AND progress = 100") == 1,
                "the student finished Cucumber BDD");

        // An UPDATE that matches nothing is not an error: it changes 0 rows
        try (PreparedStatement statement = connection.prepareStatement("UPDATE users SET role = ? WHERE username = ?")) {
            statement.setString(1, "Admin");
            statement.setString(2, "nobody");
            check(statement.executeUpdate() == 0, "updating an unknown user changes no rows");
        }
    }

    private static void deleteAndVerify(Connection connection) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement("DELETE FROM users WHERE username = ?")) {
            statement.setString(1, "newbie");
            check(statement.executeUpdate() == 1, "one user deleted");
        }
        check(countWhere(connection, "username = 'newbie'") == 0, "the deleted user is gone");
    }

    /**
     * A transaction groups changes so they are saved together with commit(), or undone together
     * with rollback(). Tests use rollback to leave shared data as they found it.
     */
    private static void rollbackTransaction(Connection connection) throws SQLException {
        connection.setAutoCommit(false);       // start collecting changes instead of saving each one
        try {
            try (Statement statement = connection.createStatement()) {
                statement.executeUpdate("UPDATE users SET locked = TRUE");
            }
            // Inside the transaction, the change is visible
            check(countWhere(connection, "locked = TRUE") == 4, "inside the transaction every user is locked");

            connection.rollback();             // undo everything since setAutoCommit(false)
        } finally {
            connection.setAutoCommit(true);    // always restore it, or later statements are never saved
        }
        check(countWhere(connection, "locked = TRUE") == 1, "after rollback only the locked user is locked");
    }

    /** Negative test: the database refuses a duplicate username. */
    private static void constraintViolation(Connection connection) {
        try (PreparedStatement statement = connection.prepareStatement(
                "INSERT INTO users (id, username, full_name, role) VALUES (?, ?, ?, ?)")) {
            statement.setInt(1, 99);
            statement.setString(2, "admin");   // already taken
            statement.setString(3, "Second Admin");
            statement.setString(4, "Admin");
            statement.executeUpdate();
            throw new AssertionError("A duplicate username should have been refused");
        } catch (SQLException e) {
            // SQLState is a standard code: class 23 means an integrity constraint was broken,
            // and 23505 is a unique-key violation on most databases
            check(e.getSQLState().startsWith("23"), "the duplicate is refused with SQLState " + e.getSQLState());
        }
    }

    // ====================================================================== Combining with the tests

    /**
     * Checks test data before a run: every login user in the config must exist in the database
     * and not be locked, except the one meant to be locked.
     */
    private static void configUsersExistInDatabase(Connection connection) throws SQLException {
        for (String role : List.of("admin", "student", "locked")) {
            String username = User.withRole(role).username();
            try (PreparedStatement statement = connection.prepareStatement("SELECT locked FROM users WHERE username = ?")) {
                statement.setString(1, username);
                try (ResultSet resultSet = statement.executeQuery()) {
                    check(resultSet.next(), "config user '" + username + "' exists in the database");
                    boolean shouldBeLocked = role.equals("locked");
                    check(resultSet.getBoolean("locked") == shouldBeLocked,
                            "'" + username + "' is " + (shouldBeLocked ? "" : "not ") + "locked");
                }
            }
        }
    }

    // ====================================================================== DatabaseClient

    /** The framework's wrapper: same checks with less code, and it closes statements for you. */
    private static void withDatabaseClient() {
        // A second connection: DB_CLOSE_DELAY=-1 in the URL keeps the in-memory data between connections
        try (DatabaseClient db = DatabaseClient.fromConfig()) {

            // A single value. COUNT(*) is a long on most databases, so compare through Number
            Number count = (Number) db.queryForValue("SELECT COUNT(*) FROM enrollments WHERE progress = ?", 100);
            check(count.intValue() == 2, "two enrollments are complete");

            // One row as a map of lower-case column name to value
            Map<String, Object> student = db.queryForRow("SELECT username, role, email FROM users WHERE id = ?", 2);
            check("student".equals(student.get("username")), "user 2 is student");
            check("Learner".equals(student.get("role")), "student's role is Learner");

            // No row: null
            check(db.queryForRow("SELECT * FROM users WHERE id = ?", 404) == null, "no row for id 404");

            // Many rows
            List<Map<String, Object>> cheap = db.queryForList(
                    "SELECT title FROM courses WHERE price < ? ORDER BY price", new BigDecimal("30"));
            check(cheap.size() == 3, "three courses cost under 30");
            check("Selenium Basics".equals(cheap.get(0).get("title")), "the cheapest is Selenium Basics");

            // Insert, verify, clean up
            check(db.update("INSERT INTO courses (id, title, price) VALUES (?, ?, ?)", 6, "SQL for Testers", new BigDecimal("9.99")) == 1,
                    "the wrapper inserted a course");
            check("SQL for Testers".equals(db.queryForValue("SELECT title FROM courses WHERE id = ?", 6)), "the course reads back");
            check(db.update("DELETE FROM courses WHERE id = ?", 6) == 1, "the wrapper deleted the course");
        }
    }

    // ====================================================================== Helpers

    /** Counts users that match the condition. */
    private static int countWhere(Connection connection, String condition) throws SQLException {
        return count(connection, "users", condition);
    }

    // Only for fixed table names and conditions written in this file: joining strings into SQL is
    // safe only for text you wrote yourself. Values from outside always go through ? parameters.
    private static int count(Connection connection, String table, String condition) throws SQLException {
        try (Statement statement = connection.createStatement();
             ResultSet resultSet = statement.executeQuery("SELECT COUNT(*) FROM " + table + " WHERE " + condition)) {
            resultSet.next();
            return resultSet.getInt(1);
        }
    }

    /** A plain check, since JUnit is not used here. Stops the run at the first failure. */
    private static void check(boolean condition, String description) {
        if (!condition) {
            throw new AssertionError("Failed: " + description);
        }
        passed++;
        System.out.println("  PASS " + description);
    }
}
