pipeline {
    agent any

    stages {
        stage('Build') {
            steps {
                echo '=== Этап Build: компиляция Java-кода ==='
                sh 'mvn compile'
            }
        }

        stage('Test') {
            steps {
                echo '=== Этап Test: запуск JUnit-тестов ==='
                sh 'mvn test'
            }
        }

        stage('Project Information') {
            steps {
                echo '=== Этап Project Information: сведения о Maven-проекте ==='
                sh 'mvn help:evaluate -Dexpression=project.groupId -q -DforceStdout'
                sh 'mvn help:evaluate -Dexpression=project.artifactId -q -DforceStdout'
                sh 'mvn help:evaluate -Dexpression=project.version -q -DforceStdout'
            }
        }

        stage('Package') {
            steps {
                echo '=== Этап Package: сборка JAR ==='
                sh 'mvn package -DskipTests12123'
            }
        }
    }
}
