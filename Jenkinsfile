// Fonctionne sur un agent Windows (bat) ou Linux (sh).
def lancer(String commande) {
    if (isUnix()) {
        sh commande
    } else {
        bat commande
    }
}

def livraison(String action) {
    lancer("java -cp target/reservations-1.0.0.jar ma.uca.code212.livraison.Livraison ${action} ${params.INFRA} ${env.GIT_COMMIT} ${env.BUILD_NUMBER}")
}

pipeline {
    agent any

    options {
        disableConcurrentBuilds()
    }

    parameters {
        choice(name: 'INFRA', choices: ['auto', 'docker', 'sans-docker'],
               description: 'docker : Testcontainers et registre OCI. sans-docker : PostgreSQL embarque et registre simule. auto : docker si disponible.')
        choice(name: 'SCENARIO', choices: ['normal', 'migration-cassee', 'pact-sans-commit', 'image-differente', 'retour-arriere', 'version-degradee'],
               description: 'Scenario de demonstration. Seuls normal et retour-arriere doivent reussir.')
        // Jenkins transmet automatiquement ce paramètre comme variable d'environnement REGISTRE.
        string(name: 'REGISTRE', defaultValue: 'localhost:5000', description: 'Registre OCI (mode docker)')
    }

    stages {
        stage('Tests et persistance') {
            steps {
                script {
                    def cassee = params.SCENARIO == 'migration-cassee'
                    lancer("mvn -B clean test \"-Dinfra=${params.INFRA}\" \"-Ddemo.migration.cassee=${cassee}\" \"-Dsuite.exclus=pact-consumer,pact-provider\" -Dskip.provider=true")
                }
            }
            post {
                always {
                    junit 'target/surefire-reports/TEST-*.xml'
                }
                failure {
                    script {
                        catchError(buildResult: 'FAILURE', stageResult: 'FAILURE') {
                            lancer("java -cp target/classes ma.uca.code212.livraison.Evenements BUILD_ECHEC ${env.GIT_COMMIT} ${env.BUILD_NUMBER}")
                        }
                    }
                }
            }
        }

        stage('Pact : generation du contrat') {
            steps {
                script {
                    lancer('mvn -B test -Dtest=ContratConsommateurTest -Dskip.provider=true')
                }
                archiveArtifacts artifacts: 'target/pacts/*.json'
            }
            post {
                always {
                    junit 'target/surefire-reports/TEST-*ContratConsommateurTest.xml'
                }
            }
        }

        stage('Pact : verification fournisseur') {
            steps {
                script {
                    def sansCommit = params.SCENARIO == 'pact-sans-commit'
                    lancer("mvn -B test -Dskip.suite=true \"-Ddemo.pact.sans.commit=${sansCommit}\"")
                }
            }
            post {
                always {
                    junit 'target/surefire-reports/TEST-*ContratFournisseurTest.xml'
                }
                failure {
                    echo 'PROMOTION BLOQUEE : le contrat Pact est rompu.'
                }
            }
        }

        stage('Paquet et SBOM') {
            steps {
                script {
                    // Les tests ont déjà tourné dans les étapes précédentes.
                    lancer('mvn -B package -Dskip.suite=true -Dskip.provider=true')
                }
                archiveArtifacts artifacts: 'target/reservations-1.0.0.jar,target/sbom-jar.json', fingerprint: true
            }
        }

        stage('Publication et provenance') {
            steps {
                script {
                    livraison('publier')
                }
                archiveArtifacts artifacts: 'target/livraison/provenance.json'
            }
        }

        stage('Controle du digest') {
            steps {
                script {
                    livraison(params.SCENARIO == 'image-differente' ? 'verifier-autre-image' : 'verifier')
                }
            }
        }

        stage('Promotion') {
            steps {
                echo "PROMOTION AUTORISEE pour le commit ${env.GIT_COMMIT}, build ${env.BUILD_NUMBER}."
            }
        }

        stage('Analyse de la version candidate') {
            steps {
                script {
                    def variante = params.SCENARIO == 'version-degradee' ? 'degrade' : 'sain'
                    lancer("java -cp target/reservations-1.0.0.jar ma.uca.code212.livraison.Canari ${variante} ${params.INFRA} ${env.GIT_COMMIT} ${env.BUILD_NUMBER}")
                }
            }
            post {
                always {
                    archiveArtifacts artifacts: 'target/canari/*', allowEmptyArchive: true
                }
            }
        }

        stage('Recette locale') {
            steps {
                script {
                    def action = params.SCENARIO == 'retour-arriere' ? 'deployer-puis-restaurer' : 'deployer'
                    lancer("java -cp target/reservations-1.0.0.jar ma.uca.code212.livraison.Recette ${action} ${params.INFRA} ${env.GIT_COMMIT} ${env.BUILD_NUMBER}")
                }
            }
            post {
                always {
                    archiveArtifacts artifacts: 'target/recette/*', allowEmptyArchive: true
                }
            }
        }

        stage('Mesures de livraison') {
            steps {
                script {
                    // Période : les 7 derniers jours UTC, jour courant inclus. Le rapport affiche les bornes.
                    lancer('java mesures/Mesures.java livraison target/recette/evenements.csv 7j target/mesures/rapport.md')
                }
                archiveArtifacts artifacts: 'target/mesures/rapport.md'
            }
        }
    }

    post {
        failure {
            echo "Build en echec (scenario ${params.SCENARIO}) : la promotion n'a pas eu lieu."
        }
    }
}
