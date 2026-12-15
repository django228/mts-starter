package ru.mts.itmo.finalwork;

import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

@Tag("assignment")
class DbStudentTest {

    @Test
    @Tag("db")
    @DisplayName("DB01: созданный заказ сохраняется в базе с правильными значениями")
    void DB01_savedOrderHasExpectedColumns() throws Exception {
        try (TestSupport t = new TestSupport()) {
            var response = t.request(
                    "POST", "/api/orders", "alice",
                    "{\"title\":\"Тетрадь\",\"quantity\":2}"
            );
            assertEquals(201, response.statusCode());

            JsonNode order = App.JSON.readTree(response.body());
            String id = order.get("id").asText();

            try (Connection connection = t.app.database().connection();
                 PreparedStatement statement = connection.prepareStatement(
                         "SELECT owner, title, quantity, total_rub, status FROM orders WHERE id = ?")) {
                statement.setString(1, id);

                try (ResultSet result = statement.executeQuery()) {
                    assertTrue(result.next());
                    assertEquals("alice", result.getString("owner"));
                    assertEquals("Тетрадь", result.getString("title"));
                    assertEquals(2, result.getInt("quantity"));
                    assertEquals(2000, result.getInt("total_rub"));
                    assertEquals("NEW", result.getString("status"));
                }
            }
        }
    }

    @Test
    @Tag("db")
    @Tag("smoke")
    @DisplayName("DB02: база отклоняет заказ с количеством меньше одного")
    void DB02_databaseRejectsInvalidQuantity() throws Exception {
        try (TestSupport t = new TestSupport();
             Connection connection = t.app.database().connection()) {
            String id = UUID.randomUUID().toString();

            SQLException error = assertThrows(SQLException.class, () -> {
                try (PreparedStatement statement = connection.prepareStatement(
                        "INSERT INTO orders (id, owner, title, quantity, total_rub, status) " +
                                "VALUES (?, ?, ?, ?, ?, ?)")) {
                    statement.setString(1, id);
                    statement.setString(2, "alice");
                    statement.setString(3, "Некорректный заказ");
                    statement.setInt(4, 0);
                    statement.setInt(5, 1000);
                    statement.setString(6, "NEW");
                    statement.executeUpdate();
                }
            });

            assertEquals("23513", error.getSQLState());

            try (PreparedStatement statement = connection.prepareStatement(
                    "SELECT COUNT(*) FROM orders WHERE id = ?")) {
                statement.setString(1, id);
                try (ResultSet result = statement.executeQuery()) {
                    result.next();
                    assertEquals(0, result.getInt(1));
                }
            }
        }
    }
}
