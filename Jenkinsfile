
pipeline {
    agent any

    environment {
        DOCKER_BIN = 'C:\\Users\\Oumnia\\AppData\\Local\\Programs\\DockerDesktop\\resources\\bin'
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
    }

    post {
        success {
            archiveArtifacts artifacts: 'target/*.jar',
                             fingerprint: true
        }
    }
}
