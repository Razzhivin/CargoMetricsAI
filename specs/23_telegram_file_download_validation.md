# Спецификация Итерации №2: Патч №23 — Прямое скачивание файлов Telegram через `RestClient` и проверка сигнатуры изображения

## 1. Контекст и Проблема
При передаче скачанного из Telegram изображения в Yandex AI Studio API возвращает ошибку `400 Bad Request: image_url.url does not contain valid image data: image: unknown format`. Причина — `telegramClient.downloadFileAsStream` возвращает пустой массив байтов или невалидный контент (например, без подстановки `botToken` в путь скачивания).

## 2. Архитектурное Решение

### 2.1. Прямое скачивание файла по официальному URL Telegram File API (`CargoMetricsTelegramBot.java`)
В методе `downloadImage(String fileId, int index)`:
1. Выполнить `GetFile` через `telegramClient` и получить `String filePath = telegramFile.getFilePath();`.
2. Сформировать прямой URL скачивания: `String downloadUrl = "https://telegram.org" + botToken + "/" + filePath;`.
3. Скачать массив `byte[] bytes` через Spring `RestClient` (или `URI.create(downloadUrl).toURL().openStream()`), залогировав размер скачанного файла:
   `log.info("Скачан файл из Telegram: path={}, size={} bytes", filePath, bytes.length);`
4. Добавить жесткую валидацию перед созданием `InMemoryMultipartFile`:
    * Если `bytes == null || bytes.length < 100` — выбросить `IllegalStateException("Получен пустой или поврежденный файл из Telegram (size=" + (bytes == null ? 0 : bytes.length) + ")")`.
    * Определить реальный MIME-тип по магическим байтам заголовка (`bytes[0] == (byte) 0xFF && bytes[1] == (byte) 0xD8` -> `"image/jpeg"`, `bytes[0] == (byte) 0x89 && bytes[1] == (byte) 0x50` -> `"image/png"`, `RIFF...WEBP` -> `"image/webp"`). Если ни одна сигнатура не совпала — залогировать первые 100 байт в виде строки (для диагностики HTML/JSON ответа) и выбросить исключение.

## 3. Критерии приемки (DoD)
1. В логах при обработке фото выводится реальный размер файла в байтах (например, `size=145230 bytes`).
2. `CargoAnalysisServiceImpl` успешно получает ответ от Yandex DeepSeek V4.1 Flash без ошибки `image: unknown format`.
3. В Telegram-чат возвращается готовая карточка логиста с расчетом.
