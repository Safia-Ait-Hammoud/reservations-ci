pipeline {
    agent any

    stages {
        stage('Révision') {
            steps {
                script {
                    env.REV = checkout(scm).GIT_COMMIT
                }
                echo "Révision testée par les deux JDK : ${env.REV}"
            }
        }

        stage('Tests multi-JDK') {
            parallel {

                stage('JDK 17') {
                    tools { jdk 'JDK17' }
                    steps {
                        ws('reservations-jdk17') {
                            checkout([$class: 'GitSCM',
                                      branches: [[name: env.REV]],
                                      userRemoteConfigs: scm.userRemoteConfigs])
                            bat 'java -version'
                            bat 'mvn -version'
                            bat 'mvn -B clean verify'
                        }
                    }
                    post {
                        always {
                            ws('reservations-jdk17') {
                                junit 'target/surefire-reports/TEST-*.xml'
                            }
                        }
                    }
                }

                stage('JDK 21') {
                    tools { jdk 'JDK21' }
                    steps {
                        ws('reservations-jdk21') {
                            checkout([$class: 'GitSCM',
                                      branches: [[name: env.REV]],
                                      userRemoteConfigs: scm.userRemoteConfigs])
                            bat 'java -version'
                            bat 'mvn -version'
                            bat 'mvn -B clean verify'
                        }
                    }
                    post {
                        always {
                            ws('reservations-jdk21') {
                                junit 'target/surefire-reports/TEST-*.xml'
                            }
                        }
                    }
                }
            }
        }
    }
}