# Лабораторная работа №5 — статический анализ и журналирование

Проект: Fitness App (вариант №3 — фитнес-центр).

## Что реализовано

- Maven Checkstyle Plugin и конфигурация `checkstyle.xml`.
- SLF4J API и Logback для журналирования.
- `TrainingService.enrollClient()`:
  - `INFO` — клиент успешно записан на тренировку;
  - `WARN` — на тренировке нет свободных мест;
  - `ERROR` — непредвиденная ошибка репозитория; исключение после записи в журнал пробрасывается дальше.
- Jenkins Pipeline с этапами `Checkout → Build → Static Analysis → Test → Package`.

## Локальная проверка (Linux / Arch Linux)

Из корня проекта:

```bash
mvn clean compile
mvn checkstyle:check
mvn test
mvn package -DskipTests -Pdev
```

Для запуска приложения:

```bash
mvn package -Pdev
java -jar target/fitness-app-1.0-SNAPSHOT.jar
```

## Эксперимент Checkstyle

1. Временно добавьте в один из Java-файлов wildcard-импорт, например `import java.util.*;`.
2. Выполните `mvn checkstyle:check`.
3. Зафиксируйте сообщение Checkstyle с файлом, строкой и правилом `AvoidStarImport`.
4. Удалите wildcard-импорт и повторите команду. Проверка должна завершиться успешно.

Для демонстрации в Jenkins отправьте временное нарушение отдельным коммитом. Pipeline должен завершиться ошибкой на этапе `Static Analysis`, не переходя к `Test` и `Package`. Затем исправьте нарушение и отправьте следующий коммит.

## Журналирование

Тесты `shouldEnrollClient`, `shouldNotEnrollWhenTrainingIsFull` и `shouldLogErrorWhenRepositoryFails` демонстрируют уровни `INFO`, `WARN` и `ERROR` соответственно. Конфигурация Logback находится в `src/main/resources/logback.xml`.
