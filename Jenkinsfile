
pipeline {
    agent any

    environment {
        DOCKER_BIN = 'C:\\Users\\Oumnia\\AppData\\Local\\Programs\\DockerDesktop\\resources\\bin'
        REGISTRY_IMAGE = 'localhost:5000/reservations'
        REGISTRY_URL = 'http://127.0.0.1:5000'
    }

    options {
        skipDefaultCheckout()
        skipStagesAfterUnstable()
    }

    stages {

        stage('Checkout') {
            steps {
                checkout scm
                bat 'git rev-parse HEAD'
            }
        }

        stage('Vérification Docker') {
            steps {
                withEnv(["PATH+DOCKER=${env.DOCKER_BIN}"]) {
                    bat 'whoami'
                    bat 'where docker'
                    bat 'docker version'
                }
            }
        }

        stage('Vérification Maven') {
            steps {
                bat 'mvn -B clean verify'
            }
            post {
                always {
                    junit testResults: 'target/surefire-reports/TEST-*.xml,target/failsafe-reports/TEST-*.xml'

                    archiveArtifacts artifacts: 'target/pacts/*.json',
                                     allowEmptyArchive: true,
                                     fingerprint: true
                }
            }
        }

        stage('Construction et publication Docker') {

            steps {

                withEnv(["PATH+DOCKER=${env.DOCKER_BIN}"]) {

                    script {

                        env.GIT_SHA = bat(
                            returnStdout: true,
                            script: '@git rev-parse HEAD'
                        ).trim()

                        env.IMAGE_VERSION =
                            "${env.GIT_SHA}-b${env.BUILD_NUMBER}"

                        env.IMAGE_TAG =
                            "${env.REGISTRY_IMAGE}:${env.IMAGE_VERSION}"
                    }

                    bat '''
                        docker build --label "org.opencontainers.image.revision=%GIT_SHA%" --label "ma.uca.code212.build-number=%BUILD_NUMBER%" -t "%IMAGE_TAG%" .
                    '''

                    bat 'docker push "%IMAGE_TAG%"'
                }
            }
        }

        stage('Récupération du digest') {
            steps {

                powershell '''

                    $headers = @{
                        Accept = "application/vnd.oci.image.index.v1+json, application/vnd.oci.image.manifest.v1+json, application/vnd.docker.distribution.manifest.list.v2+json, application/vnd.docker.distribution.manifest.v2+json"
                    }

                    $uri = "$($env:REGISTRY_URL)/v2/reservations/manifests/$($env:IMAGE_VERSION)"

                    $response = Invoke-WebRequest `
                        -UseBasicParsing `
                        -Method Head `
                        -Uri $uri `
                        -Headers $headers

                    $digest = [string]$response.Headers["Docker-Content-Digest"]

                    if ($digest -notmatch "^sha256:[0-9a-f]{64}$") {
                        throw "Digest invalide ou introuvable"
                    }

                    $imageRef = "$($env:REGISTRY_IMAGE)@$digest"

                    Write-Host "Commit : $env:GIT_SHA"
                    Write-Host "Build : $env:BUILD_NUMBER"
                    Write-Host "Digest : $digest"
                    Write-Host "Image : $imageRef"

                    Set-Content `
                        -Path "target/image-ref.txt" `
                        -Value $imageRef `
                        -Encoding Ascii
                '''
            }
        }

    }

    post {
        success {
            archiveArtifacts artifacts: 'target/*.jar,target/image-ref.txt',
                             fingerprint: true
        }
    }
}
