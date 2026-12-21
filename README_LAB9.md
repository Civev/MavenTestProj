# Лабораторная работа №9 — надежность Fitness App

Вариант 3: фитнес-центр. Работа выполняется поверх проекта ЛР №8, отдельный проект не создается.

## Что добавлено

- Проверки входных данных при создании тренировки и записи клиента.
- Отказ при отсутствии тренировки, свободных мест, повторной записи и превышении лимита активных записей.
- Проверка вместимости на границах: недопустимые `-1` и `0`, допустимое значение `1`, максимальный лимит `4` и превышение `5`.
- Проверки того, что неудачная операция не изменяет список участников.
- Восстановление после отказа: после освобождения места новая корректная запись проходит.
- `NotificationService` и `FailingNotificationService` для контролируемого отказа дополнительной зависимости. Ошибка уведомления логируется и учитывается в метриках, но уже созданная запись не отменяется.
- Метрики ошибок приложения, неуспешных записей и отказов уведомлений.
- Дополнительный класс `TrainingReliabilityTest`.
- Этап `Reliability Testing` в Jenkins Pipeline между `Test` и `Package`.

## Запуск тестов локально

```bash
mvn -B -Pdev clean test
mvn -B -Pdev -Dtest=TrainingReliabilityTest test
mvn -B checkstyle:check
```

## Новые метрики

- `fitness_training_enrollments_total` — все попытки записи.
- `fitness_training_enrollments_success_total` — успешные записи.
- `fitness_training_enrollments_full_total` — отказы из-за заполненной тренировки.
- `fitness_training_enrollments_failed_total` — неуспешные записи, с меткой `reason`.
- `fitness_application_errors_total` — обработанные ошибки приложения.
- `fitness_notifications_errors_total` — ошибки дополнительной службы уведомлений.

## PromQL для Grafana

Общее количество попыток:

```promql
fitness_training_enrollments_total
```

Успешные записи:

```promql
fitness_training_enrollments_success_total
```

Неуспешные записи:

```promql
fitness_training_enrollments_failed_total
```

Ошибки приложения:

```promql
fitness_application_errors_total
```

Ошибки уведомлений:

```promql
fitness_notifications_errors_total
```

Количество событий за выбранный промежуток времени можно отображать через `increase(<metric>[5m])`.

## Моделирование сбоев

1. **Некорректные входные данные:** тест `shouldRejectNegativeAndMissingClientParameters` передает отрицательный ID, `null` вместо клиента и отрицательный ID тренировки.
2. **Ошибка конфигурации:** тесты `ApplicationConfigTest.shouldRejectZeroLimit` и `shouldRejectMissingRequiredParameter` проверяют нулевой лимит и отсутствие обязательного параметра.
3. **Отказ зависимости:** `FailingNotificationService` выбрасывает `IllegalStateException`; тест `shouldKeepEnrollmentWhenNotificationDependencyFails` проверяет логирование, метрики и сохранение основной записи.
4. **Восстановление:** тест `shouldRecoverAndAcceptValidEnrollmentAfterRejectedOperation` проверяет успешную запись после предыдущего отказа.

## Проверка Jenkins

В Pipeline после обычного этапа `Test` выполняется `Reliability Testing`:

```bash
mvn -B -Pdev -Dtest=TrainingReliabilityTest test
```

Если хотя бы один тест завершится ошибкой, Jenkins остановит Pipeline до `Package`, `Deploy` и `Run and Verify`.

Чтобы продемонстрировать остановку Pipeline, временно измените ожидаемый результат одного assertion в `TrainingReliabilityTest`, отправьте изменение в Git и запустите Jenkins. Должен завершиться ошибкой именно этап `Reliability Testing`, а `Package` и `Deploy` должны быть пропущены. После демонстрации восстановите assertion и отправьте исправление.

## Dashboard Grafana

Готовый Dashboard находится в `monitoring/grafana/fitness-reliability-dashboard.json`. В Grafana откройте **Dashboards → New → Import**, загрузите этот JSON и выберите существующий Prometheus datasource. В Dashboard предусмотрены панели общего количества операций, успешных и неуспешных записей, ошибок приложения и изменения показателей за 5 минут.
