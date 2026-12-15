package ru.mts.itmo.finalwork;

import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

@Tag("assignment")
class ApiStudentTest {

    @Test
    @Tag("api")
    @DisplayName("API01: заказ создаётся и доступен владельцу по ID")
    void API01_createOrderOverHttp() throws Exception {
        try (TestSupport t = new TestSupport()) {
            var created = t.request(
                    "POST", "/api/orders", "alice",
                    "{\"title\":\"  Книга  \",\"quantity\":3}"
            );

            assertEquals(201, created.statusCode());

            JsonNode order = App.JSON.readTree(created.body());
            String id = order.get("id").asText();

            assertFalse(id.isBlank());
            assertEquals("alice", order.get("owner").asText());
            assertEquals("Книга", order.get("title").asText());
            assertEquals(3, order.get("quantity").asInt());
            assertEquals(2700, order.get("totalRub").asInt());
            assertEquals("NEW", order.get("status").asText());

            var read = t.request("GET", "/api/orders/" + id, "alice", null);
            assertEquals(200, read.statusCode());
            assertEquals(id, App.JSON.readTree(read.body()).get("id").asText());
        }
    }

    @Test
    @Tag("api")
    @DisplayName("API02: количество больше пяти отклоняется без создания заказа")
    void API02_invalidQuantityIsRejected() throws Exception {
        try (TestSupport t = new TestSupport()) {
            var response = t.request(
                    "POST", "/api/orders", "alice",
                    "{\"title\":\"Книга\",\"quantity\":6}"
            );

            assertEquals(400, response.statusCode());
            assertEquals("VALIDATION", App.JSON.readTree(response.body()).get("code").asText());

            var orders = t.request("GET", "/api/orders", "alice", null);
            assertEquals(200, orders.statusCode());
            assertEquals(0, App.JSON.readTree(orders.body()).size());
        }
    }

    @Test
    @Tag("api")
    @Tag("smoke")
    @DisplayName("API03: другой пользователь не может прочитать чужой заказ")
    void API03_anotherUserCannotRead() throws Exception {
        try (TestSupport t = new TestSupport()) {
            var created = t.request(
                    "POST", "/api/orders", "alice",
                    "{\"title\":\"Личная книга\",\"quantity\":1}"
            );
            assertEquals(201, created.statusCode());

            String id = App.JSON.readTree(created.body()).get("id").asText();
            var response = t.request("GET", "/api/orders/" + id, "bob", null);

            assertEquals(403, response.statusCode());
            assertEquals("FORBIDDEN", App.JSON.readTree(response.body()).get("code").asText());
            assertFalse(response.body().contains("Личная книга"));
        }
    }
}
