pipeline {
    agent any

    stages {
        stage('Build & Test (DEV)') {
            steps {
                echo '=== Сборка проекта и запуск тестов для DEV-окружения ==='
                // Команда 'package' автоматически выполнит и компиляцию, и тесты.
                // Флаг -Pdev активирует настройки для DEV из вашего pom.xml.
                sh 'mvn clean package -Pdev'
            }
        }

        stage('Project Information') {
            steps {
                echo '=== Сведения о Maven-проекте ==='
                // Оставляем вывод информации, если он вам необходим для логов
                sh 'mvn help:evaluate -Dexpression=project.groupId -q -DforceStdout'
                echo '' // Перенос строки для красоты в логах
                sh 'mvn help:evaluate -Dexpression=project.artifactId -q -DforceStdout'
                echo ''
                sh 'mvn help:evaluate -Dexpression=project.version -q -DforceStdout'
                echo ''
            }
        }
    }

    post {
        always {
            echo '=== Сбор отчетов о результатах тестирования ==='
            // Заставит Jenkins прочитать сгенерированные JUnit XML-отчеты
            // и построить красивый график прохождения тестов на главной странице сборки.
            junit '**/target/surefire-reports/*.xml'
        }
    }
}
