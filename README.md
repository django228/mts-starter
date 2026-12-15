# Учебный магазин — итоговая работа ИТМО

Небольшой учебный проект для итоговой работы по тестированию ПО. Сам магазин уже готов. Здесь находятся приложение, десять тестовых сценариев и инструменты проверки.

## Что установить

- JDK 21
- Maven 3.9+
- Chromium через Playwright

Проверьте версии командами java -version и mvn -version.

## Подготовка

В корне проекта выполните:

    mvn -B -ntp test-compile
    mvn -B -ntp exec:java -Dexec.mainClass=com.microsoft.playwright.CLI -Dexec.args="install chromium"
    java tools/RunChecks.java preflight

На Linux для установки браузера может понадобиться install --with-deps chromium.

## Проверка тестов

    java tools/RunChecks.java full
    java tools/RunChecks.java smoke
    java tools/RunChecks.java failure

full запускает все десять сценариев. smoke запускает три проверки, отмеченные тегом smoke. failure проверяет, что намеренная ошибка делает прогон неуспешным.

Результаты сохраняются в artifacts/: там находятся сводка, логи, результаты JUnit и отчёт Allure.

## Запуск приложения

    mvn compile exec:java -Dexec.mainClass=ru.mts.itmo.finalwork.App

После запуска откройте http://127.0.0.1:8080. Данные хранятся в H2 в памяти и очищаются после остановки приложения.

Полное задание, спецификация и шаблон отчёта находятся в исходном комплекте итоговой работы.
