def lancerPs(String fichier, String code) {
    writeFile file: fichier, text: code
    bat "\"%PS%\" -NoProfile -NonInteractive -ExecutionPolicy Bypass -File ${fichier}"
}

pipeline {
    agent any

    options {
        skipDefaultCheckout()
    }

    environment {
        APP_PORT = '8091'
        PS = 'C:\\Windows\\System32\\WindowsPowerShell\\v1.0\\powershell.exe'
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

        stage('Archivage du JAR') {
            steps {
                archiveArtifacts artifacts: 'target/reservations-1.0.0.jar', fingerprint: true
                stash name: 'jar-valide', includes: 'target/reservations-1.0.0.jar'
                script {
                    env.JAR_SHA = bat(
                        returnStdout: true,
                        script: '@"%PS%" -NoProfile -Command "(Get-FileHash target/reservations-1.0.0.jar -Algorithm SHA256).Hash.ToLower()"'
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
                timeout(time: 5, unit: 'MINUTES')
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

                        lancerPs('verif.ps1', '''
$ErrorActionPreference = 'Stop'
$hash = (Get-FileHash target/reservations-1.0.0.jar -Algorithm SHA256).Hash.ToLower()
Write-Output "SHA-256 du JAR transfere : $hash"
if ($hash -ne $env:JAR_SHA) {
    Write-Output "ERREUR : le SHA-256 attendu etait $env:JAR_SHA"
    exit 1
}
Write-Output "Les deux SHA-256 sont identiques."
''')

                        try {
                            lancerPs('lancer.ps1', '''
$ErrorActionPreference = 'Stop'
$proc = Start-Process -FilePath java -ArgumentList '-jar', 'target/reservations-1.0.0.jar', $env:APP_PORT -PassThru -WindowStyle Hidden -RedirectStandardOutput app.log -RedirectStandardError app.err
$proc.Id | Out-File app.pid -Encoding ascii
Write-Output "Application demarree (PID $($proc.Id)) sur le port $env:APP_PORT"

$ok = $false
for ($i = 1; $i -le 15; $i++) {
    try {
        $r = Invoke-WebRequest -Uri "http://127.0.0.1:$($env:APP_PORT)/health" -UseBasicParsing -TimeoutSec 2
        Write-Output "Tentative $i : HTTP $($r.StatusCode), contenu = $($r.Content.Trim())"
        if ($r.StatusCode -eq 200 -and $r.Content.Trim() -eq 'ok') { $ok = $true; break }
    } catch {
        Write-Output "Tentative $i : pas encore prete"
    }
    Start-Sleep -Seconds 1
}
if (-not $ok) {
    Write-Output "ERREUR : /health n'a pas repondu 200 et ok apres 15 tentatives"
    exit 1
}
Write-Output "Health check reussi."
''')
                        } finally {
                            lancerPs('arreter.ps1', '''
if (Test-Path app.pid) {
    $procId = (Get-Content app.pid).Trim()
    Stop-Process -Id $procId -Force -ErrorAction SilentlyContinue
    Write-Output "Processus $procId arrete."
}
''')
                        }
                    }
                }
            }
        }
    }
}