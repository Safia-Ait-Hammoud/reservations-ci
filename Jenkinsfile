// Fonctionne sur un agent Windows (bat) ou Linux (sh).
def lancer(String commande) {
    if (isUnix()) {
        sh commande
    } else {
        bat commande
    }
}

pipeline {
    agent any

    options {
        disableConcurrentBuilds()
    }

    parameters {
        choice(name: 'INFRA', choices: ['auto', 'docker', 'sans-docker'],
               description: 'docker : Testcontainers. sans-docker : PostgreSQL embarque. auto : docker si disponible.')
        choice(name: 'SCENARIO', choices: ['normal', 'migration-cassee'],
               description: 'migration-cassee doit echouer avant la livraison.')
    }

    stages {
        stage('Tests et persistance') {
            steps {
                script {
                    def cassee = params.SCENARIO == 'migration-cassee'
                    lancer("mvn -B clean verify \"-Dinfra=${params.INFRA}\" \"-Ddemo.migration.cassee=${cassee}\"")
                }
            }
            post {
                always {
                    junit 'target/surefire-reports/TEST-*.xml'
                }
            }
        }

        stage('Livraison') {
            steps {
                archiveArtifacts artifacts: 'target/reservations-1.0.0.jar', fingerprint: true
                echo "LIVRAISON AUTORISEE pour le commit ${env.GIT_COMMIT}, build ${env.BUILD_NUMBER}."
            }
        }
    }

    post {
        failure {
            echo "Build en echec (scenario ${params.SCENARIO}) : la livraison n'a pas eu lieu."
        }
    }
}
