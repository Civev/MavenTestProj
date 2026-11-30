pipeline {
    agent any

    options {
        // Checkout выполняется отдельным этапом ниже.
        skipDefaultCheckout(true)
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
            }
        }

        stage('Package') {
            steps {
                echo '=== Сборка JAR после успешного анализа и тестирования ==='
                sh 'mvn -B -Pdev package -DskipTests'
            }
        }
        stage('Monitoring Health Check') {
            steps {
                echo '=== Проверка системы мониторинга ==='

                sh '''
                    echo "Проверка конфигурации Prometheus..."
                    test -s monitoring/prometheus/prometheus.yml

                    echo "Проверка Docker Compose..."
                    test -s monitoring/prometheus/docker-compose.yml

                    echo "Проверка доступности Prometheus..."
                    curl --fail --silent --show-error \
                        http://localhost:9090/-/healthy

                    echo
                    echo "Проверка доступности Grafana..."
                    curl --fail --silent --show-error \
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
    }

    post {
        always {
            echo '=== Публикация отчётов JUnit (если тесты успели запуститься) ==='
            junit allowEmptyResults: true, testResults: '**/target/surefire-reports/*.xml'
            archiveArtifacts allowEmptyArchive: true, artifacts: 'target/*.jar'
        }
    }
}
