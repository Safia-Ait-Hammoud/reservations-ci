pipeline {
    agent any

    options {
        skipDefaultCheckout()
    }

    stages {
        stage('Checkout') {
            steps {
                checkout scm
            }
        }

        stage('Vérification Maven') {
            steps {
                bat 'mvn -B clean verify'
            }
            post {
                always {
                    junit 'target/surefire-reports/TEST-*.xml'
                }
                success {
                    recordCoverage(
                        tools: [[parser: 'JACOCO', pattern: 'target/site/jacoco/jacoco.xml']]
                    )
                }
            }
        }

        stage('Analyse SonarQube') {
            when { expression { env.CHANGE_ID == null } }
            steps {
                withSonarQubeEnv('SonarLocal') {
                    bat 'mvn -B org.sonarsource.scanner.maven:sonar-maven-plugin:5.1.0.4751:sonar -Dsonar.projectKey=reservations-ci -Dsonar.projectVersion=1.0.0'
                }
            }
        }

        stage('Quality Gate') {
            when { expression { env.CHANGE_ID == null } }
            steps {
                timeout(time: 5, unit: 'MINUTES') {
                    waitForQualityGate abortPipeline: true
                }
            }
        }

        stage('Livraison de démonstration') {
            when { expression { env.CHANGE_ID == null } }
            steps {
                echo 'Livraison de démonstration : le code a passé la barrière qualité.'
            }
        }
    }
}