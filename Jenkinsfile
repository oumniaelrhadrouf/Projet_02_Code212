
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

        stage('Génération SBOM') {

            steps {

                withEnv(["PATH+DOCKER=${env.DOCKER_BIN}"]) {

                    powershell '''

                        $ErrorActionPreference = "Stop"

                        $imageRef = (
                            Get-Content "target/image-ref.txt" -Raw
                        ).Trim()

                        $targetDir = (Resolve-Path "target").Path
                        $archive = Join-Path $targetDir "image.tar"

                        Write-Host "Image analysée : $imageRef"

                        docker pull --platform linux/amd64 $imageRef

                        if ($LASTEXITCODE -ne 0) {
                            throw "Impossible de récupérer l'image"
                        }

                        $imageId = (
                            docker image inspect --platform linux/amd64 --format '{{.Id}}' $imageRef
                        ).Trim()

                        if ($LASTEXITCODE -ne 0) {
                            throw "Impossible d'identifier l'image"
                        }

                        docker image save --platform linux/amd64 --output $archive $imageId

                        if ($LASTEXITCODE -ne 0) {
                            throw "Impossible d'exporter l'image"
                        }

                        docker run --rm --mount "type=bind,source=$targetDir,target=/work" anchore/syft:v1.57.2 "docker-archive:/work/image.tar" -o "cyclonedx-json=/work/sbom.cdx.json"

                        if ($LASTEXITCODE -ne 0) {
                            throw "Génération du SBOM échouée"
                        }

                        $sbom = Get-Content "target/sbom.cdx.json" -Raw |
                            ConvertFrom-Json

                        if ($sbom.bomFormat -ne "CycloneDX") {
                            throw "Format SBOM invalide"
                        }

                        Write-Host "Format : $($sbom.bomFormat)"
                        Write-Host "Version : $($sbom.specVersion)"
                        Write-Host "Nombre de composants : $($sbom.components.Count)"

                        Remove-Item $archive -Force
                    '''
                }
            }
        }

        stage('Provenance') {
            steps {

                powershell '''

                    $ErrorActionPreference = "Stop"

                    $imageRef = (
                        Get-Content "target/image-ref.txt" -Raw
                    ).Trim()

                    $parts = $imageRef -split "@", 2

                    if ($parts.Count -ne 2) {
                        throw "Référence image invalide"
                    }

                    $digest = $parts[1]

                    if ($digest -notmatch "^sha256:[0-9a-f]{64}$") {
                        throw "Digest invalide"
                    }

                    $jarHash = (
                        Get-FileHash "target/reservations-1.0.0.jar" -Algorithm SHA256
                    ).Hash.ToLowerInvariant()

                    $sbomHash = (
                        Get-FileHash "target/sbom.cdx.json" -Algorithm SHA256
                    ).Hash.ToLowerInvariant()

                    $provenance = [ordered]@{

                        schemaVersion = 1

                        project = "reservations"

                        commit = $env:GIT_SHA

                        buildNumber = [int]$env:BUILD_NUMBER

                        buildUrl = $env:BUILD_URL

                        passed = $true

                        image = $parts[0]

                        digest = $digest

                        imageRef = $imageRef

                        tag = $env:IMAGE_TAG

                        platform = "linux/amd64"

                        jarSha256 = $jarHash

                        sbomSha256 = $sbomHash

                        generatedAt = (Get-Date).ToUniversalTime().ToString("o")
                    }

                    $provenance |
                        ConvertTo-Json -Depth 5 |
                        Set-Content "target/provenance.json" -Encoding UTF8

                    Get-Content "target/provenance.json"
                '''
            }
        }

        stage('Signature provenance') {

            steps {

                withCredentials([
                    file(
                        credentialsId: 'code212-provenance-key',
                        variable: 'PROVENANCE_KEYSTORE'
                    ),
                    string(
                        credentialsId: 'code212-provenance-password',
                        variable: 'PROVENANCE_PASSWORD'
                    )
                ]) {

                    powershell '''

                        $ErrorActionPreference = "Stop"

                        $certificate = [System.Security.Cryptography.X509Certificates.X509Certificate2]::new(
                            $env:PROVENANCE_KEYSTORE,
                            $env:PROVENANCE_PASSWORD,
                            [System.Security.Cryptography.X509Certificates.X509KeyStorageFlags]::EphemeralKeySet
                        )

                        try {

                            $rsa = [System.Security.Cryptography.X509Certificates.RSACertificateExtensions]::GetRSAPrivateKey(
                                $certificate
                            )

                            $manifestPath = (
                                Resolve-Path "target/provenance.json"
                            ).Path

                            $data = [System.IO.File]::ReadAllBytes(
                                $manifestPath
                            )

                            $signature = $rsa.SignData(
                                $data,
                                [System.Security.Cryptography.HashAlgorithmName]::SHA256,
                                [System.Security.Cryptography.RSASignaturePadding]::Pkcs1
                            )

                            $signaturePath = Join-Path (
                                Resolve-Path "target"
                            ).Path "provenance.sig"

                            [System.IO.File]::WriteAllBytes(
                                $signaturePath,
                                $signature
                            )

                            Write-Host "Provenance signée avec succès"

                        } finally {

                            if ($null -ne $rsa) {
                                $rsa.Dispose()
                            }

                            $certificate.Dispose()
                        }
                    '''
                }
            }
        }

        stage('Verification provenance') {

            steps {

                withCredentials([
                    file(
                        credentialsId: 'code212-provenance-public',
                        variable: 'PROVENANCE_CERT'
                    )
                ]) {

                    powershell '''

                        $ErrorActionPreference = "Stop"

                        # 1. Vérifier la signature numérique

                        $certificate = [System.Security.Cryptography.X509Certificates.X509Certificate2]::new(
                            $env:PROVENANCE_CERT
                        )

                        $rsa = [System.Security.Cryptography.X509Certificates.RSACertificateExtensions]::GetRSAPublicKey(
                            $certificate
                        )

                        try {

                            $manifestBytes = [System.IO.File]::ReadAllBytes(
                                (Resolve-Path "target/provenance.json").Path
                            )

                            $signature = [System.IO.File]::ReadAllBytes(
                                (Resolve-Path "target/provenance.sig").Path
                            )

                            $valid = $rsa.VerifyData(
                                $manifestBytes,
                                $signature,
                                [System.Security.Cryptography.HashAlgorithmName]::SHA256,
                                [System.Security.Cryptography.RSASignaturePadding]::Pkcs1
                            )

                            if (-not $valid) {
                                throw "PROMOTION REFUSEE : signature invalide"
                            }

                            Write-Host "Signature valide"

                        } finally {
                            $rsa.Dispose()
                            $certificate.Dispose()
                        }

                        # 2. Lire le manifeste vérifié

                        $manifest = Get-Content "target/provenance.json" -Raw |
                            ConvertFrom-Json

                        if (
                            $manifest.commit -cne $env:GIT_SHA -or
                            $manifest.buildNumber -ne [int]$env:BUILD_NUMBER -or
                            $manifest.passed -ne $true -or
                            $manifest.image -cne $env:REGISTRY_IMAGE
                        ) {
                            throw "PROMOTION REFUSEE : provenance incoherente"
                        }

                        # 3. Vérifier les empreintes des artefacts

                        $jarHash = (
                            Get-FileHash "target/reservations-1.0.0.jar" -Algorithm SHA256
                        ).Hash.ToLowerInvariant()

                        $sbomHash = (
                            Get-FileHash "target/sbom.cdx.json" -Algorithm SHA256
                        ).Hash.ToLowerInvariant()

                        if (
                            $manifest.jarSha256 -cne $jarHash -or
                            $manifest.sbomSha256 -cne $sbomHash
                        ) {
                            throw "PROMOTION REFUSEE : artefact modifie"
                        }

                        # 4. Sélectionner le tag candidat

                        $candidateTag = $env:CANDIDATE_TAG

                        if ([string]::IsNullOrWhiteSpace($candidateTag)) {
                            $candidateTag = $env:IMAGE_VERSION
                        }

                        if ($candidateTag -notmatch "^[0-9a-f]{40}-b[1-9][0-9]*$") {
                            throw "Tag candidat invalide"
                        }

                        # 5. Récupérer le véritable digest du candidat

                        $headers = @{
                            Accept = "application/vnd.oci.image.index.v1+json, application/vnd.oci.image.manifest.v1+json, application/vnd.docker.distribution.manifest.list.v2+json, application/vnd.docker.distribution.manifest.v2+json"
                        }

                        $uri = "$($env:REGISTRY_URL)/v2/reservations/manifests/$candidateTag"

                        $response = Invoke-WebRequest `
                            -UseBasicParsing `
                            -Method Head `
                            -Uri $uri `
                            -Headers $headers

                        $actualDigest = [string]$response.Headers["Docker-Content-Digest"]

                        Write-Host "Digest attendu : $($manifest.digest)"
                        Write-Host "Digest candidat : $actualDigest"

                        # 6. Comparer les digests

                        if ($actualDigest -cne $manifest.digest) {
                            throw "PROMOTION REFUSEE : digest different"
                        }

                        $verifiedImage = "$($env:REGISTRY_IMAGE)@$actualDigest"

                        Set-Content "target/verified-image.txt" `
                            -Value $verifiedImage `
                            -Encoding Ascii

                        Write-Host "PROVENANCE VERIFIEE"

                    '''
                }
            }
        }

        stage('Approbation encadrant') {

            steps {

                script {

                    def image = readFile(
                        'target/verified-image.txt'
                    ).trim()

                    timeout(time: 10, unit: 'MINUTES') {

                        input message: "Autoriser le deploiement de ${image} ?",
                              ok: 'Autoriser'
                    }

                    writeFile file: 'target/approved-image.txt',
                              text: image + '\n'

                    echo "IMAGE APPROUVEE : ${image}"
                }
            }
        }

    }

    parameters {
        string(
            name: 'CANDIDATE_TAG',
            defaultValue: '',
            description: 'Tag candidat. Vide = image du build courant.'
        )
    }

    post {
        success {
           archiveArtifacts artifacts: 'target/*.jar,target/image-ref.txt,target/sbom.cdx.json,target/provenance.json,target/provenance.sig,target/verified-image.txt,target/approved-image.txt',
                            fingerprint: true
        }
    }
}
