pipeline {
    agent any

    parameters {
        choice(
            name: 'ENVIRONMENT',
            choices: ['dev', 'test'],
            description: 'Конфигурация приложения для развертывания'
        )
        booleanParam(
            name: 'SIMULATE_TEST_FAILURE',
            defaultValue: false,
            description: 'Учебная проверка: искусственно остановить Pipeline после тестов'
        )
        booleanParam(
            name: 'SIMULATE_DEPLOY_FAILURE',
            defaultValue: false,
            description: 'Учебная проверка: испортить конфигурацию и проверить Rollback'
        )
    }

    options {
        skipDefaultCheckout(true)
    }

    environment {
        DEPLOY_DIR = '/home/Civ/JenkinsDeploy/FitnessApp'
        APP_JAR_NAME = 'application.jar'
    }

    stages {
        stage('Checkout') {
            steps {
                echo '=== Получение исходного кода из Git ==='
                checkout scm
            }
        }

        stage('Build') {
            steps {
                echo '=== Компиляция проекта для DEV-окружения ==='
                sh 'mvn -B -Pdev clean compile'
            }
        }

        stage('Static Analysis') {
            steps {
                echo '=== Статический анализ исходного кода (Checkstyle) ==='
                sh 'mvn -B checkstyle:check'
            }
        }

        stage('Test') {
            steps {
                echo '=== Запуск модульных тестов JUnit ==='
                sh 'mvn -B -Pdev test'
                script {
                    if (params.SIMULATE_TEST_FAILURE) {
                        error('Искусственная ошибка: проверка блокировки Deploy.')
                    }
                }
            }
        }

        stage('Reliability Testing') {
            steps {
                echo '=== Дополнительные проверки надежности приложения ==='
                sh 'mvn -B -Pdev -Dtest=TrainingReliabilityTest test'
            }
        }

        stage('Package') {
            steps {
                echo '=== Сборка исполняемого JAR ==='
                sh '''
                    set -eu
                    mvn -B -Pdev package -DskipTests
                    test -s target/fitness-app-1.0-SNAPSHOT.jar
                    jar tf target/fitness-app-1.0-SNAPSHOT.jar >/dev/null
                    echo "JAR собран: target/fitness-app-1.0-SNAPSHOT.jar"
                    sha256sum target/fitness-app-1.0-SNAPSHOT.jar
                '''
            }
        }

        stage('Monitoring Health Check') {
            steps {
                echo '=== Проверка системы мониторинга ==='
                sh '''
                    set -eu
                    echo "Проверка конфигурации Prometheus..."
                    test -s monitoring/prometheus/prometheus.yml

                    echo "Проверка Docker Compose..."
                    test -s monitoring/prometheus/docker-compose.yml

                    echo "Проверка доступности Prometheus..."
                    curl --fail --silent --show-error \\
                        http://localhost:9090/-/healthy

                    echo
                    echo "Проверка доступности Grafana..."
                    curl --fail --silent --show-error \\
                        http://localhost:3000/api/health

                    echo
                    echo "Система мониторинга доступна."
                '''
            }
        }

        stage('Project Information') {
            steps {
                echo '=== Сведения о Maven-проекте ==='
                sh 'mvn -B help:evaluate -Dexpression=project.groupId -q -DforceStdout'
                sh 'mvn -B help:evaluate -Dexpression=project.artifactId -q -DforceStdout'
                sh 'mvn -B help:evaluate -Dexpression=project.version -q -DforceStdout'
            }
        }

        stage('Deploy') {
            steps {
                echo "=== Развертывание приложения (${params.ENVIRONMENT}) ==="
                sh '''
                    set -eu

                    SOURCE_JAR="target/fitness-app-1.0-SNAPSHOT.jar"
                    test -s "$SOURCE_JAR"
                    test -s config/dev.properties
                    test -s config/test.properties

                    mkdir -p "$DEPLOY_DIR/config" "$DEPLOY_DIR/backup"
                    BACKUP_DIR="$DEPLOY_DIR/backup"
                    HAD_PREVIOUS="$BACKUP_DIR/previous-deployment-existed"
                    NO_PREVIOUS="$BACKUP_DIR/no-previous-deployment"

                    rollback_copy_error() {
                        result=$?
                        if [ "$result" -ne 0 ]; then
                            if [ -f "$HAD_PREVIOUS" ]; then
                                cp "$BACKUP_DIR/previous-application.jar" \
                                    "$DEPLOY_DIR/$APP_JAR_NAME"
                                for name in dev.properties test.properties; do
                                    if [ -f "$BACKUP_DIR/$name" ]; then
                                        cp "$BACKUP_DIR/$name" "$DEPLOY_DIR/config/$name"
                                    else
                                        rm -f "$DEPLOY_DIR/config/$name"
                                    fi
                                done
                                echo "Предыдущая версия восстановлена после ошибки Deploy."
                            elif [ -f "$NO_PREVIOUS" ]; then
                                rm -f "$DEPLOY_DIR/$APP_JAR_NAME"
                                rm -f "$DEPLOY_DIR/config/dev.properties" \
                                    "$DEPLOY_DIR/config/test.properties"
                                echo "Первое развертывание не завершилось; приложение удалено."
                            else
                                echo "Ошибка до замены файлов; текущая версия не изменялась."
                            fi
                        fi
                        exit "$result"
                    }
                    trap rollback_copy_error EXIT

                    rm -f "$HAD_PREVIOUS" "$NO_PREVIOUS"
                    rm -f "$BACKUP_DIR/previous-application.jar" \
                        "$BACKUP_DIR/dev.properties" "$BACKUP_DIR/test.properties"

                    if [ -f "$DEPLOY_DIR/$APP_JAR_NAME" ]; then
                        cp "$DEPLOY_DIR/$APP_JAR_NAME" \
                            "$BACKUP_DIR/previous-application.jar"
                        for name in dev.properties test.properties; do
                            if [ -f "$DEPLOY_DIR/config/$name" ]; then
                                cp "$DEPLOY_DIR/config/$name" "$BACKUP_DIR/$name"
                            fi
                        done
                        touch "$HAD_PREVIOUS"
                        echo "Предыдущая версия сохранена в $BACKUP_DIR."
                    else
                        touch "$NO_PREVIOUS"
                        echo "Предыдущая версия отсутствует: это первое развертывание."
                    fi

                    cp "$SOURCE_JAR" "$DEPLOY_DIR/$APP_JAR_NAME.tmp"
                    mv "$DEPLOY_DIR/$APP_JAR_NAME.tmp" "$DEPLOY_DIR/$APP_JAR_NAME"
                    cp config/dev.properties "$DEPLOY_DIR/config/dev.properties"
                    cp config/test.properties "$DEPLOY_DIR/config/test.properties"

                    cmp -s "$SOURCE_JAR" "$DEPLOY_DIR/$APP_JAR_NAME"
                    cmp -s config/dev.properties "$DEPLOY_DIR/config/dev.properties"
                    cmp -s config/test.properties "$DEPLOY_DIR/config/test.properties"

                    if [ "$SIMULATE_DEPLOY_FAILURE" = "true" ]; then
                        echo "Учебный режим: записываем недопустимый лимит для проверки Rollback."
                        printf 'max.training.participants=0\\nmax.active.bookings.per.client=1\\n' \
                            > "$DEPLOY_DIR/config/$ENVIRONMENT.properties"
                    fi

                    test -s "$DEPLOY_DIR/config/dev.properties"
                    test -s "$DEPLOY_DIR/config/test.properties"
                    echo "JAR и конфигурации скопированы в $DEPLOY_DIR."
                    sha256sum "$DEPLOY_DIR/$APP_JAR_NAME"
                    trap - EXIT
                '''
            }
        }

        stage('Run and Verify') {
            steps {
                echo "=== Запуск и Smoke Testing (${params.ENVIRONMENT}) ==="
                withCredentials([
                    string(
                        credentialsId: 'fitness-admin-cancel-secret',
                        variable: 'ADMIN_CANCEL_SECRET'
                    )
                ]) {
                    sh '''
                        set -eu
                        CONFIG_FILE="$DEPLOY_DIR/config/$ENVIRONMENT.properties"
                        LOG_FILE="$DEPLOY_DIR/run-$ENVIRONMENT.log"
                        test -s "$DEPLOY_DIR/$APP_JAR_NAME"
                        test -s "$CONFIG_FILE"

                        set +e
                        java -Dapp.config="$CONFIG_FILE" \\
                            -jar "$DEPLOY_DIR/$APP_JAR_NAME" --smoke-test \
                            > "$LOG_FILE" 2>&1
                        JAVA_STATUS=$?
                        set -e
                        cat "$LOG_FILE"

                        if [ "$JAVA_STATUS" -ne 0 ] || ! grep -q '^SMOKE_TEST_OK$' "$LOG_FILE"; then
                            echo "Smoke Testing завершился ошибкой (код: $JAVA_STATUS)."
                            BACKUP_DIR="$DEPLOY_DIR/backup"
                            if [ -f "$BACKUP_DIR/previous-deployment-existed" ]; then
                                cp "$BACKUP_DIR/previous-application.jar" \
                                    "$DEPLOY_DIR/$APP_JAR_NAME"
                                for name in dev.properties test.properties; do
                                    if [ -f "$BACKUP_DIR/$name" ]; then
                                        cp "$BACKUP_DIR/$name" "$DEPLOY_DIR/config/$name"
                                    else
                                        rm -f "$DEPLOY_DIR/config/$name"
                                    fi
                                done
                                echo "ROLLBACK_OK: предыдущая версия приложения и конфигурации восстановлены."
                            elif [ -f "$BACKUP_DIR/no-previous-deployment" ]; then
                                rm -f "$DEPLOY_DIR/$APP_JAR_NAME"
                                rm -f "$DEPLOY_DIR/config/dev.properties" \\
                                    "$DEPLOY_DIR/config/test.properties"
                                echo "ROLLBACK_UNAVAILABLE: предыдущей версии не было; неудачный артефакт удалён."
                            else
                                echo "ROLLBACK_ERROR: маркер резервной копии не найден."
                            fi
                            if [ "$JAVA_STATUS" -ne 0 ]; then
                                exit "$JAVA_STATUS"
                            fi
                            exit 1
                        fi

                        echo "Smoke Testing успешно завершён для окружения $ENVIRONMENT."
                    '''
                }
            }
        }
    }

    post {
        always {
            echo '=== Публикация отчётов JUnit (если тесты успели запуститься) ==='
            junit allowEmptyResults: true, testResults: '**/target/surefire-reports/*.xml'
            archiveArtifacts allowEmptyArchive: true, artifacts: 'target/*.jar'
        }
    }
}
