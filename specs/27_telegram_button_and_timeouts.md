# Спецификация Итерации №2: Патч №27 — Обработка кнопки «Подключить компанию» и увеличение сетевых таймаутов Telegram-клиента

## 1. Контекст и Проблемы
1. При нажатии на Inline-кнопку «🚀 Подключить компанию» пользователь остается в чате без обратной связи (не обрабатывается соответствующий `CallbackQuery` или не задана прямая URL-ссылка).
2. При работе через VPN стандартный 10-секундный таймаут `OkHttpTelegramClient` приводит к `SocketTimeoutException: Read timed out` на этапе TLS-рукопожатия (`getFile`).

## 2. Изменения в кодовой базе

### 2.1. Настройка таймаутов `OkHttpClient` (`TelegramBotConfig.java`)
Сконфигурировать `TelegramClient` с увеличенными таймаутами (30 секунд на подключение и чтение) и автоматическим ретраем при обрывах соединения:

```java
    @Bean
    public TelegramClient telegramClient(@Value("\${telegram.bot.token}") String botToken) {
        OkHttpClient okHttpClient = new OkHttpClient.Builder()
                .connectTimeout(Duration.ofSeconds(30))
                .readTimeout(Duration.ofSeconds(30))
                .writeTimeout(Duration.ofSeconds(30))
                .retryOnConnectionFailure(true)
                .build();
        return new OkHttpTelegramClient(okHttpClient, botToken);
    }
```

### 2.2. Гарантированная работа кнопки «🚀 Подключить компанию» (`CargoMetricsTelegramBot.java` и `TelegramNotificationFormatter.java`)
1. Кнопка «🚀 Подключить компанию» должна работать через `callbackData` (например, `CONNECT_COMPANY`), чтобы фиксировать лид даже у пользователей со скрытым номером телефона:
    * В обработчике `CallbackQuery`:
        * Обязательно вызвать `AnswerCallbackQuery` (чтобы убрать «часики» загрузки на кнопке в интерфейсе Telegram).
        * Отправить пользователю в чат карточку с прямыми контактами:
          ```text
          🤝 <b>Подключение отдела логистики</b>
   
          Для настройки бота под ваш автопарк и запуска пилотного периода свяжитесь с руководителем проекта:
          👤 <b>Дмитрий Разживин</b>
          📞 Телефон / MAX: <code>+7 (904) 185-45-30</code>
          💬 Telegram: https://t.me
          ```
        * Отправить срочное уведомление администратору (`adminChatId`):
          `🔥 ЗАЯВКА НА ПОДКЛЮЧЕНИЕ! Пользователь @username (ID: <chatId>) нажал кнопку «Подключить компанию».`

## 3. Критерии приемки (DoD)
1. При клике на «🚀 Подключить компанию» сразу исчезает индикатор загрузки на кнопке, пользователю приходят контакты (Телефон, Telegram, MAX), а администратор получает уведомление о лиде.
2. Таймауты соединения с Telegram API увеличены до 30 секунд.
