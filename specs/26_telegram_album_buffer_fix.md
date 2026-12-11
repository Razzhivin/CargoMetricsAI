# Спецификация Итерации №2: Патч №26 — Исправление потери кадров при буферизации медиаальбомов (`mediaGroupId`)

## 1. Контекст и Проблема
При отправке альбома из 2–3 фотографий в логах фиксируется приход всех `Update` (`updateId=26519475`, `26519476`), однако скачивается и передается в `CargoAnalysisService` только 1 файл.
Причины:
1. Потенциальная перезапись списка `fileId` в `mediaGroupBuffer` при конкурентном приходе обновлений с разницей в 1 миллисекунду (`21:57:39.418` и `21:57:39.419`).
2. Недостаточный таймаут ожидания всех частей альбома при работе через нестабильное/медленное сетевое соединение (1500 мс может сработать раньше, чем Telegram доставит 2-й и 3-й `Update`).

## 2. Изменения в `org.cargometricsai.bot.CargoMetricsTelegramBot`

1. **Атомарное накопление кадров в `mediaGroupBuffer`:**
   Заменить логику добавления в `mediaGroupBuffer` на потокобезопасный `compute`:
   ```java
   AtomicBoolean isFirstFrame = new AtomicBoolean(false);
   mediaGroupBuffer.compute(mediaGroupId, (key, existingList) -> {
       if (existingList == null) {
           isFirstFrame.set(true);
           List<String> newList = Collections.synchronizedList(new ArrayList<>());
           newList.add(fileId);
           return newList;
       }
       existingList.add(fileId);
       return existingList;
   });
   ```

2. **Увеличение окна буферизации альбома до 2500 мс (2.5 секунды):**
   Если `isFirstFrame.get() == true`, планировать задачу через `scheduler.schedule(..., 2500, TimeUnit.MILLISECONDS)`.

3. **Логирование количества собранных файлов из альбома:**
   Перед началом скачивания обязательно выводить в лог количество собранных `fileId`:
   `log.info("Альбом mediaGroupId={} собран: всего файлов для скачивания = {}", mediaGroupId, fileIds.size());`
   И при скачивании каждого файла логировать его порядковый номер:
   `log.info("Скачивание файла {}/{} из Telegram: path={}", i + 1, fileIds.size(), filePath);`

## 3. Критерии приемки (DoD)
1. При отправке альбома из 2 фотографий в логах выводится: `Альбом mediaGroupId=... собран: всего файлов для скачивания = 2`.
2. Последовательно логируется скачивание `1/2` и `2/2`, и оба изображения передаются в `CargoAnalysisServiceImpl`.
