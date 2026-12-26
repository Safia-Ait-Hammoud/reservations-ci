pipeline {
    agent any

    options {
        skipDefaultCheckout()
    }

    environment {
        APP_PORT = '8091'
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
                    bat 'mvn -B org.sonarsource.scanner.maven:sonar-maven-plugin:5.1.0.4751:sonar -Dsonar.projectKey=reservations-ci -Dsonar.projectVersion=1.0.1'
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

        stage('Archivage du JAR') {
            steps {
                archiveArtifacts artifacts: 'target/reservations-1.0.0.jar', fingerprint: true
                stash name: 'jar-valide', includes: 'target/reservations-1.0.0.jar'
                script {
                    env.JAR_SHA = powershell(
                        returnStdout: true,
                        script: '(Get-FileHash target/reservations-1.0.0.jar -Algorithm SHA256).Hash.ToLower()'
                    ).trim()
                }
                echo "SHA-256 du JAR archivé : ${env.JAR_SHA}"
            }
        }

        stage('Approbation') {
            when {
                branch 'main'
                beforeOptions true
                beforeInput true
            }
            options {
                timeout(time: 2, unit: 'MINUTES')
            }
            input {
                message 'Promouvoir le JAR validé vers la livraison locale ?'
                ok 'Approuver'
            }
            steps {
                echo 'Approbation reçue.'
            }
        }

        stage('Livraison locale') {
            when { branch 'main' }
            steps {
                script {
                    ws('deploy-reservations') {
                        deleteDir()
                        unstash 'jar-valide'

                        powershell '''
$hash = (Get-FileHash target/reservations-1.0.0.jar -Algorithm SHA256).Hash.ToLower()
Write-Output "SHA-256 du JAR transféré : $hash"
if ($hash -ne $env:JAR_SHA) {
    Write-Output "ERREUR : le SHA-256 attendu était $env:JAR_SHA"
    exit 1
}
Write-Output "Les deux SHA-256 sont identiques."
'''

                        try {
                            powershell '''
$proc = Start-Process -FilePath java -ArgumentList '-jar', 'target/reservations-1.0.0.jar', $env:APP_PORT -PassThru -WindowStyle Hidden -RedirectStandardOutput app.log -RedirectStandardError app.err
$proc.Id | Out-File app.pid -Encoding ascii
Write-Output "Application démarrée (PID $($proc.Id)) sur le port $env:APP_PORT"

$ok = $false
for ($i = 1; $i -le 15; $i++) {
    try {
        $r = Invoke-WebRequest -Uri "http://127.0.0.1:$($env:APP_PORT)/health" -UseBasicParsing -TimeoutSec 2
        Write-Output "Tentative $i : HTTP $($r.StatusCode), contenu = $($r.Content.Trim())"
        if ($r.StatusCode -eq 200 -and $r.Content.Trim() -eq 'ok') { $ok = $true; break }
    } catch {
        Write-Output "Tentative $i : pas encore prête"
    }
    Start-Sleep -Seconds 1
}
if (-not $ok) {
    Write-Output "ERREUR : /health n'a pas répondu 200 et ok après 15 tentatives"
    exit 1
}
Write-Output "Health check réussi."
'''
                        } finally {
                            powershell '''
if (Test-Path app.pid) {
    $procId = (Get-Content app.pid).Trim()
    Stop-Process -Id $procId -Force -ErrorAction SilentlyContinue
    Write-Output "Processus $procId arrêté."
}
'''
                        }
                    }
                }
            }
        }
    }
}