package ru.mts.itmo.finalwork;

import java.sql.*;
import java.util.*;

public final class Database implements OrderRepository, AutoCloseable {
    private final String url;
    private final Connection anchor;

    public Database(String url) throws SQLException {
        this.url = url;
        anchor = DriverManager.getConnection(url);
        try (Statement statement = anchor.createStatement()) {
            statement.execute("CREATE TABLE IF NOT EXISTS orders (" +
                    "id VARCHAR(36) PRIMARY KEY, owner VARCHAR(30) NOT NULL, " +
                    "title VARCHAR(80) NOT NULL, quantity INT NOT NULL CHECK(quantity BETWEEN 1 AND 5), " +
                    "total_rub INT NOT NULL CHECK(total_rub > 0), " +
                    "status VARCHAR(16) NOT NULL CHECK(status IN ('NEW','CANCELLED')))");
        } catch (SQLException ex) {
            anchor.close();
            throw ex;
        }
    }

    public Connection connection() throws SQLException {
        return DriverManager.getConnection(url);
    }

    @Override
    public void insert(Order order) {
        try (Connection connection = connection();
             PreparedStatement statement = connection.prepareStatement("INSERT INTO orders VALUES (?,?,?,?,?,?)")) {
            statement.setString(1, order.id());
            statement.setString(2, order.owner());
            statement.setString(3, order.title());
            statement.setInt(4, order.quantity());
            statement.setInt(5, order.totalRub());
            statement.setString(6, order.status());
            statement.executeUpdate();
        } catch (SQLException ex) {
            throw new IllegalStateException("Database insert failed", ex);
        }
    }

    @Override
    public Optional<Order> find(String id) {
        try (Connection connection = connection();
             PreparedStatement statement = connection.prepareStatement("SELECT * FROM orders WHERE id=?")) {
            statement.setString(1, id);
            try (ResultSet result = statement.executeQuery()) {
                return result.next() ? Optional.of(row(result)) : Optional.empty();
            }
        } catch (SQLException ex) {
            throw new IllegalStateException("Database read failed", ex);
        }
    }

    @Override
    public List<Order> list(String owner) {
        try (Connection connection = connection();
             PreparedStatement statement = connection.prepareStatement("SELECT * FROM orders WHERE owner=? ORDER BY id")) {
            statement.setString(1, owner);
            List<Order> rows = new ArrayList<>();
            try (ResultSet result = statement.executeQuery()) {
                while (result.next()) rows.add(row(result));
            }
            return rows;
        } catch (SQLException ex) {
            throw new IllegalStateException("Database list failed", ex);
        }
    }

    @Override
    public boolean cancel(String id, String owner) {
        try (Connection connection = connection();
             PreparedStatement statement = connection.prepareStatement(
                     "UPDATE orders SET status='CANCELLED' WHERE id=? AND owner=? AND status='NEW'")) {
            statement.setString(1, id);
            statement.setString(2, owner);
            return statement.executeUpdate() == 1;
        } catch (SQLException ex) {
            throw new IllegalStateException("Database update failed", ex);
        }
    }

    private static Order row(ResultSet result) throws SQLException {
        return new Order(
                result.getString("id"), result.getString("owner"), result.getString("title"),
                result.getInt("quantity"), result.getInt("total_rub"), result.getString("status")
        );
    }

    @Override
    public void close() throws SQLException {
        anchor.close();
    }
}
