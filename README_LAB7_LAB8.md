# ЛР №7 и №8 — фитнес-центр

## Конфигурация (ЛР №7)

Лимиты хранятся отдельно от исходного кода:

| Параметр | `dev` | `test` |
|---|---:|---:|
| Максимум участников одной тренировки | 2 | 4 |
| Максимум активных записей одного клиента | 1 | 2 |

Приложение проверяет наличие параметров, целочисленный формат и положительность значений. Для запуска используется точный путь к конфигурации:

```bash
ADMIN_CANCEL_SECRET=dummy-secret java \
  -Dapp.config="$PWD/config/dev.properties" \
  -jar target/fitness-app-1.0-SNAPSHOT.jar --smoke-test

ADMIN_CANCEL_SECRET=dummy-secret java \
  -Dapp.config="$PWD/config/test.properties" \
  -jar target/fitness-app-1.0-SNAPSHOT.jar --smoke-test
```

Для обычного запуска без `--smoke-test` приложение дополнительно поднимает Prometheus endpoint на `http://localhost:8081/metrics`. Smoke-сценарий завершается самостоятельно и возвращает ненулевой код при нарушении ожидаемого поведения.

## Jenkins Credentials

В Jenkins необходимо создать credential типа **Secret text**:

- ID: `fitness-admin-cancel-secret`
- Secret: любое учебное значение, например `dummy-secret`

Секрет передаётся только через `withCredentials` в Pipeline и не хранится в Git или `.properties`.

## Развертывание (ЛР №8)

Jenkins использует каталог вне workspace:

```text
/home/Civ/JenkinsDeploy/FitnessApp/
├── application.jar
├── config/
│   ├── dev.properties
│   └── test.properties
├── backup/
│   ├── previous-application.jar
│   ├── dev.properties
│   └── test.properties
└── run-dev.log / run-test.log
```

Порядок Pipeline: Checkout → Build → Static Analysis → Test → Package → Monitoring Health Check → Project Information → Deploy → Run and Verify.

В параметре `ENVIRONMENT` выбирается `dev` или `test`. Этап Deploy копирует именно JAR из `target/`, отдельно копирует конфигурации и сохраняет предыдущий JAR и настройки. Этап Run and Verify запускает приложение с `-Dapp.config=<путь>` и проверяет код завершения и маркер `SMOKE_TEST_OK`. При ошибке восстанавливаются предыдущие JAR и конфигурации. Если предыдущей версии не было, неудачный артефакт удаляется.

### Демонстрация обработки ошибок

- `SIMULATE_TEST_FAILURE=true` — искусственно завершает Pipeline ошибкой после тестов; Package и Deploy не выполняются.
- `SIMULATE_DEPLOY_FAILURE=true` — после копирования записывает недопустимый лимит в конфигурацию развертывания; Smoke Testing завершается ошибкой, затем Pipeline восстанавливает предыдущие JAR и конфигурации.

Для демонстрации Rollback сначала выполните обычное успешное развертывание, затем запустите Pipeline с `SIMULATE_DEPLOY_FAILURE=true`. После проверки повторно запустите Pipeline с обоими параметрами симуляции выключенными.

Каталог развертывания должен быть доступен пользователю, от имени которого запущен Jenkins. В данном проекте используется `/home/Civ/JenkinsDeploy/FitnessApp`; при другом пользователе Jenkins измените `DEPLOY_DIR` в Jenkinsfile.
