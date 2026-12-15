package ru.mts.itmo.finalwork;

import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

@Tag("assignment")
class UiStudentTest {

    @Test
    @Tag("ui")
    @Tag("smoke")
    @DisplayName("UI01: заказ можно создать, открыть и отменить")
    void UI01_createAndCancelInBrowser() throws Exception {
        try (TestSupport t = new TestSupport()) {
            Page page = t.page();

            page.locator("#title").fill("Книга");
            page.locator("#quantity").fill("3");
            page.locator("#create button[type='submit']").click();

            page.waitForFunction(
                    "() => document.querySelector('#message').textContent === 'Заказ создан'"
            );
            page.waitForFunction(
                    "() => document.querySelectorAll('#orders tr').length === 1"
            );

            Locator row = page.locator("#orders tr").first();
            assertTrue(row.innerText().contains("2700"));
            assertTrue(row.innerText().contains("NEW"));

            row.locator("button").nth(0).click();
            page.waitForFunction(
                    "() => document.querySelector('#details').textContent.includes('NEW')"
            );
            assertTrue(page.locator("#details").innerText().contains("Книга"));

            row.locator("button").nth(1).click();
            page.waitForFunction(
                    "() => document.querySelector('#orders').innerText.includes('CANCELLED')"
            );

            assertTrue(page.locator("#orders").innerText().contains("CANCELLED"));
        }
    }

    @Test
    @Tag("ui")
    @DisplayName("UI02: серверная ошибка показана, пустой заказ не добавляется")
    void UI02_showServerValidationError() throws Exception {
        try (TestSupport t = new TestSupport()) {
            Page page = t.page();

            page.locator("#title").fill("");
            page.locator("#quantity").fill("1");
            page.locator("#create button[type='submit']").click();

            page.waitForFunction(
                    "() => document.querySelector('#message').textContent.includes('Название:')"
            );

            assertTrue(page.locator("#message").innerText().contains("Название:"));
            assertEquals(0, page.locator("#orders tr").count());
        }
    }
}
