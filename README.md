# Audio Editor (Java)

Клієнт-серверний аудіоредактор на Java 17: Swing (клієнт), TCP-сокети, SQLite (JDBC) для журналу команд, FFmpeg для MP3/OGG/FLAC.

## Швидкий запуск в IntelliJ IDEA
1. `File -> Open` і виберіть папку `audio_editor_java` (де лежить `pom.xml`). Дочекайтеся імпорту Maven (завантажиться `sqlite-jdbc`).
2. У `File -> Project Structure -> Project` має бути вибраний JDK 17 або новіший.
3. Запустіть конфігурацію **Server + Client** (або по черзі **ServerMain**, потім **ClientApp**).
4. У клієнті натисніть **Connect** (за замовчуванням `localhost:5514`).
5. Спробуйте команди на тестових файлах (робочий каталог — корінь проєкту):
   ```
   open samples/demo.wav wav demo
   sat demo
   waveform
   deform 1 3 reverse
   sct saved_tracks/result.wav wav
   list_logs
   ```
   Кнопка **Help** показує повний перелік команд.

## Запуск з консолі
```
mvn compile
mvn exec:java -Dexec.mainClass=com.audioeditor.server.ServerMain    # термінал 1
mvn exec:java -Dexec.mainClass=com.audioeditor.client.ClientApp     # термінал 2
```
(потрібен доступ до Maven Central для плагіна exec).

## Примітки
- Формат `WAV` працює через стандартний Java Sound API. Для `MP3`, `OGG`, `FLAC` у системі має бути встановлений `ffmpeg` у `PATH`.
- Журнал команд зберігається у `db/audio_commands.db` (створюється автоматично в робочому каталозі).
- Порт сервера: `5514`, адреса `localhost` (див. `ServerMain`).
