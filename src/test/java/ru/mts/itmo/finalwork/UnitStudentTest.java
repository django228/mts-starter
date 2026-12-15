package ru.mts.itmo.finalwork;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;

@Tag("assignment")
class UnitStudentTest {

    @Test
    @Tag("unit")
    @DisplayName("UT01: цена одной единицы — 1000 рублей")
    void UT01_oneItemPrice() {
        assertEquals(1000, OrderService.totalRub(1));
    }

    @Test
    @Tag("unit")
    @DisplayName("UT02: скидка начинается с трёх единиц")
    void UT02_discountBoundary() {
        assertEquals(2000, OrderService.totalRub(2));
        assertEquals(2700, OrderService.totalRub(3));
        assertEquals(3600, OrderService.totalRub(4));
        assertEquals(4500, OrderService.totalRub(5));
    }

    @Test
    @Tag("unit")
    @DisplayName("UT03: неверное количество не приводит к записи заказа")
    void UT03_invalidQuantityDoesNotWrite() {
        OrderRepository repository = mock(OrderRepository.class);
        OrderService service = new OrderService(repository);

        assertThrows(
                IllegalArgumentException.class,
                () -> service.create("alice", "Книга", 0)
        );

        verifyNoInteractions(repository);
    }
}
