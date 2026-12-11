package org.cargometricsai.security;

import org.cargometricsai.service.CargoAnalysisServiceImpl;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.DisplayName;
import org.springframework.web.client.RestClientException;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Тесты безопасности логирования — SDD №29.
 * Проверяют, что конфиденциальные данные не попадают в исключения и логи.
 */
class SecureLoggingTest {

    private final CargoAnalysisServiceImpl service = new CargoAnalysisServiceImpl(null, null);

    // --- FR-02: Безопасная обработка исключений ---

    @Test
    @DisplayName("AC-01 extractJsonBlock не содержит токен бота в исключении")
    void extractJsonBlock_shouldNotContainToken() {
        String maliciousResponse = """
            Some text with token bot123456:ABC-DEF... inside
            {invalid json
            """;

        try {
            var method = CargoAnalysisServiceImpl.class.getDeclaredMethod("extractJsonBlock", String.class);
            method.setAccessible(true);
            method.invoke(service, maliciousResponse);
            fail("Expected RuntimeException");
        } catch (Exception e) {
            Throwable cause = e.getCause() instanceof RuntimeException ? e.getCause() : e;
            String message = cause.getMessage();
            assertNotNull(message);
            assertFalse(message.contains("bot123456"),
                    "Исключение не должно содержать токен бота");
            assertFalse(message.contains("ABC-DEF"),
                    "Исключение не должно содержать часть токена");
        }
    }

    @Test
    @DisplayName("AC-02 extractJsonBlock не содержит полный ответ нейросети")
    void extractJsonBlock_shouldNotContainFullResponse() {
        String longResponse = """
            Вот подробный анализ груза:
            Груз: металлическая конструкция...
            Габариты: 2.5 x 1.2 x 0.8 м...
            Вес: 450 кг...
            Рекомендации: 1) Проверьте крепление... 2) Убедитесь...
            { bad json content here
            """;

        try {
            var method = CargoAnalysisServiceImpl.class.getDeclaredMethod("extractJsonBlock", String.class);
            method.setAccessible(true);
            method.invoke(service, longResponse);
            fail("Expected RuntimeException");
        } catch (Exception e) {
            Throwable cause = e.getCause() instanceof RuntimeException ? e.getCause() : e;
            String message = cause.getMessage();
            assertNotNull(message);
            assertFalse(message.contains("Вот подробный анализ"),
                    "Исключение не должно содержать полный ответ нейросети");
            assertFalse(message.contains("Габариты: 2.5"),
                    "Исключение не должно содержать габариты из ответа");
        }
    }

    @Test
    @DisplayName("AC-03 extractJsonBlock не содержит Yandex API URL")
    void extractJsonBlock_shouldNotContainYandexUrl() {
        String responseWithUrl = """
            gpt://abc-123/deepseek-v4.1-flash/latest
            { bad json
            """;

        try {
            var method = CargoAnalysisServiceImpl.class.getDeclaredMethod("extractJsonBlock", String.class);
            method.setAccessible(true);
            method.invoke(service, responseWithUrl);
            fail("Expected RuntimeException");
        } catch (Exception e) {
            Throwable cause = e.getCause() instanceof RuntimeException ? e.getCause() : e;
            String message = cause.getMessage();
            assertNotNull(message);
            assertFalse(message.contains("gpt://"),
                    "Исключение не должно содержать Yandex model URI");
        }
    }

    // --- FR-05: Сохранение диагностической информации ---

    @Test
    @DisplayName("AC-04 extractJsonBlock выбрасывает RuntimeException при отсутствии JSON")
    void extractJsonBlock_shouldThrowRuntimeException() {
        try {
            var method = CargoAnalysisServiceImpl.class.getDeclaredMethod("extractJsonBlock", String.class);
            method.setAccessible(true);
            method.invoke(service, "no json here");
            fail("Expected RuntimeException");
        } catch (Exception e) {
            Throwable cause = e.getCause();
            assertInstanceOf(RuntimeException.class, cause,
                    "Должен выбрасываться RuntimeException");
        }
    }

    @Test
    @DisplayName("AC-05 extractJsonBlock выбрасывает RuntimeException при пустом тексте")
    void extractJsonBlock_shouldThrowForBlank() {
        try {
            var method = CargoAnalysisServiceImpl.class.getDeclaredMethod("extractJsonBlock", String.class);
            method.setAccessible(true);
            method.invoke(service, "");
            fail("Expected RuntimeException");
        } catch (Exception e) {
            Throwable cause = e.getCause();
            assertInstanceOf(RuntimeException.class, cause,
                    "Должен выбрасываться RuntimeException");
        }
    }

    @Test
    @DisplayName("AC-06 extractJsonBlock выбрасывает RuntimeException при null")
    void extractJsonBlock_shouldThrowForNull() {
        try {
            var method = CargoAnalysisServiceImpl.class.getDeclaredMethod("extractJsonBlock", String.class);
            method.setAccessible(true);
            method.invoke(service, (String) null);
            fail("Expected RuntimeException");
        } catch (Exception e) {
            Throwable cause = e.getCause();
            assertInstanceOf(RuntimeException.class, cause,
                    "Должен выбрасываться RuntimeException");
        }
    }

    // --- FR-01: Защита конфиденциальных данных ---

    @Test
    @DisplayName("AC-07 RuntimeException не содержит Telegram URL с токеном")
    void runtimeException_shouldNotContainTelegramUrl() {
        String telegramUrl = "https://api.telegram.org/file/bot123456:ABC-DEF-token/file_123456";
        String response = telegramUrl + " { bad json content here";

        try {
            var method = CargoAnalysisServiceImpl.class.getDeclaredMethod("extractJsonBlock", String.class);
            method.setAccessible(true);
            method.invoke(service, response);
            fail("Expected RuntimeException");
        } catch (Exception e) {
            Throwable cause = e.getCause() instanceof RuntimeException ? e.getCause() : e;
            String message = cause.getMessage();
            assertNotNull(message);
            assertFalse(message.contains("api.telegram.org"),
                    "Исключение не должно содержать Telegram API URL");
            assertFalse(message.contains("bot123456"),
                    "Исключение не должно содержать токен из URL");
        }
    }

    @Test
    @DisplayName("AC-08 Безопасное сообщение при отсутствии JSON")
    void extractJsonBlock_blankResponse() {
        try {
            var method = CargoAnalysisServiceImpl.class.getDeclaredMethod("extractJsonBlock", String.class);
            method.setAccessible(true);
            method.invoke(service, "   ");
            fail("Expected RuntimeException");
        } catch (Exception e) {
            Throwable cause = e.getCause();
            assertInstanceOf(RuntimeException.class, cause);
            // Проверяем, что сообщение не содержит конфиденциальных данных
            String message = cause.getMessage();
            assertNotNull(message);
            assertFalse(message.contains("bot"),
                    "Сообщение не должно содержать слово 'bot' (возможный токен)");
            assertFalse(message.contains("token"),
                    "Сообщение не должно содержать слово 'token'");
            assertFalse(message.contains("api.telegram.org"),
                    "Сообщение не должно содержать Telegram URL");
        }
    }
}
