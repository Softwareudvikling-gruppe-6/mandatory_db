param([switch]$WithDatabases)

$ErrorActionPreference = 'Stop'
$repoRoot = (Resolve-Path -LiteralPath (Join-Path $PSScriptRoot '..')).Path
$projectName = 'domain-model-contract-' + [Guid]::NewGuid().ToString('N').Substring(0, 12)
$reportRoot = Join-Path $repoRoot "backend/target/domain-model-verification/$projectName"
$cacheName = "$projectName-m2"
$mavenImage = 'maven:3.9.16-eclipse-temurin-26'
$migratorImage = "${projectName}-migrator:local"
$flywayImage = "${projectName}-flyway:local"
$containers = @()
$imagesCreated = @()
$cacheCreated = $false
$composeStarted = $false
New-Item -ItemType Directory -Force -Path $reportRoot | Out-Null
$emptyEnvironment = Join-Path $reportRoot 'empty.env'
$overrideFile = Join-Path $reportRoot 'isolation.yml'
[IO.File]::WriteAllText($emptyEnvironment, "# No developer secrets or external API keys.`n")
[IO.File]::WriteAllText($overrideFile, @"
services:
  migrations:
    image: $flywayImage
volumes:
  maven_cache:
    name: $cacheName
    external: true
"@)
$composeFile = Join-Path $repoRoot 'docker-compose.integration.yml'
$composeArguments = @('compose', '--env-file', $emptyEnvironment, '-p', $projectName,
    '-f', $composeFile, '-f', $overrideFile)

function Invoke-DockerCheck {
    param([string]$Name, [string[]]$Arguments)
    Write-Host "Running $Name"
    $previousPreference = $ErrorActionPreference
    $ErrorActionPreference = 'Continue'
    try {
        & docker @Arguments 2>&1 | ForEach-Object { $_.ToString() } |
            Tee-Object -FilePath (Join-Path $reportRoot "$Name.log")
        $result = $LASTEXITCODE
    } finally {
        $ErrorActionPreference = $previousPreference
    }
    if ($result -ne 0) {
        throw "$Name failed with exit code $result. See $reportRoot"
    }
}

function Invoke-ModelPhase {
    param([string]$Phase, [string[]]$ExtraArguments = @())
    $arguments = @('run', '--rm', '--name', "$projectName-$Phase",
        '--mount', "type=bind,source=$repoRoot,target=/source,readonly",
        '--mount', "type=bind,source=$reportRoot,target=/reports",
        '--mount', "type=volume,source=$cacheName,target=/root/.m2")
    $arguments += $ExtraArguments
    $arguments += @($mavenImage, 'sh', '/source/scripts/run-model-contracts.sh', $Phase)
    Invoke-DockerCheck -Name "phase-$Phase" -Arguments $arguments
}

function Wait-TestDatabase {
    param([string]$Container, [string[]]$Command)
    $deadline = [DateTime]::UtcNow.AddSeconds(120)
    do {
        $previousPreference = $ErrorActionPreference
        $ErrorActionPreference = 'Continue'
        try {
            & docker exec $Container @Command *> $null
            $ready = $LASTEXITCODE -eq 0
        } finally {
            $ErrorActionPreference = $previousPreference
        }
        if ($ready) { return }
        Write-Host "Waiting for disposable database $Container"
        Start-Sleep -Seconds 2
    } while ([DateTime]::UtcNow -lt $deadline)
    throw "Disposable database $Container did not become ready"
}

try {
    Invoke-DockerCheck -Name 'docker-version' -Arguments @('version')
    Invoke-DockerCheck -Name 'create-cache' -Arguments @('volume', 'create',
        '--label', "domain-model-contract=$projectName", $cacheName)
    $cacheCreated = $true
    Invoke-ModelPhase -Phase 'unit'
    Invoke-ModelPhase -Phase 'migrator'
    Invoke-ModelPhase -Phase 'lint'
    Invoke-DockerCheck -Name 'fixtures' -Arguments @('run', '--rm', '--mount',
        "type=bind,source=$repoRoot,target=/source,readonly", 'python:3.13-alpine',
        'python', '/source/scripts/verify_fixtures.py')
    $sqlRoot = Join-Path $repoRoot 'backend/src/main/resources/db/migration'
    $sqlFluffConfiguration = Join-Path $reportRoot 'sqlfluff.cfg'
    [IO.File]::WriteAllText($sqlFluffConfiguration,
        "[sqlfluff]`nlarge_file_skip_byte_limit = 0`n")
    Invoke-DockerCheck -Name 'sqlfluff' -Arguments @('run', '--rm', '--mount',
        "type=bind,source=$sqlRoot,target=/sql,readonly", '--mount',
        "type=bind,source=$sqlFluffConfiguration,target=/tmp/sqlfluff.cfg,readonly",
        '-w', '/sql', 'sqlfluff/sqlfluff:4.5.0', 'lint', '--dialect', 'mysql',
        '--config', '/tmp/sqlfluff.cfg', '.')
    Invoke-DockerCheck -Name 'migrator-image' -Arguments @('build', '-t', $migratorImage,
        (Join-Path $repoRoot 'migrator'))
    $imagesCreated += $migratorImage

    if ($WithDatabases) {
        $composeStarted = $true
        Invoke-DockerCheck -Name 'mysql-start' -Arguments ($composeArguments +
            @('up', '-d', '--wait', '--wait-timeout', '120', 'mysql'))
        Invoke-DockerCheck -Name 'mysql-setup' -Arguments ($composeArguments +
            @('up', '-d', '--build', 'db-privileges'))
        $imagesCreated += $flywayImage
        $privilegeContainer = "$projectName-db-privileges-1"
        $setupExit = & docker wait $privilegeContainer
        if ($LASTEXITCODE -ne 0 -or $setupExit -ne '0') {
            throw 'Disposable database setup or privileges failed'
        }
        Invoke-DockerCheck -Name 'mysql-integration' -Arguments ($composeArguments +
            @('run', '--rm', '--no-deps', 'integration-tests'))

        $network = "${projectName}_default"
        $mongoName = "$projectName-mongo"
        $neo4jName = "$projectName-neo4j"
        $containers += $mongoName
        Invoke-DockerCheck -Name 'mongo-start' -Arguments @('run', '--rm', '-d',
            '--name', $mongoName, '--label', "domain-model-contract=$projectName",
            '--network', $network, '--tmpfs', '/data/db', '--tmpfs', '/data/configdb', 'mongo:9.0.8')
        $containers += $neo4jName
        Invoke-DockerCheck -Name 'neo4j-start' -Arguments @('run', '--rm', '-d',
            '--name', $neo4jName, '--label', "domain-model-contract=$projectName",
            '--network', $network, '--tmpfs', '/data:rw,mode=1777', '--tmpfs', '/logs:rw,mode=1777',
            '-e', 'NEO4J_AUTH=neo4j/domain-contract-password',
            '-e', 'NEO4J_server_memory_heap_initial__size=256m',
            '-e', 'NEO4J_server_memory_heap_max__size=512m',
            '-e', 'NEO4J_server_memory_pagecache_size=128m', 'neo4j:5.26.34-community')
        Wait-TestDatabase -Container $mongoName -Command @('mongosh', '--quiet', '--eval',
            'if (db.runCommand({ping:1}).ok !== 1) { quit(1) }')
        Wait-TestDatabase -Container $neo4jName -Command @('cypher-shell', '-u', 'neo4j',
            '-p', 'domain-contract-password', 'RETURN 1')
        Invoke-ModelPhase -Phase 'database' -ExtraArguments @('--network', $network,
            '-e', 'RUN_MODEL_DATABASE_TESTS=true',
            '-e', "MODEL_MYSQL_URL=jdbc:mysql://${projectName}-mysql-1:3306/mandatory_db?allowPublicKeyRetrieval=true",
            '-e', "MODEL_MONGO_URI=mongodb://${mongoName}:27017",
            '-e', "MODEL_NEO4J_URI=bolt://${neo4jName}:7687")

        $mysqlSettings = @('-e', "SPRING_DATASOURCE_URL=jdbc:mysql://${projectName}-mysql-1:3306/mandatory_db?allowPublicKeyRetrieval=true",
            '-e', 'SPRING_DATASOURCE_USERNAME=database_readonly',
            '-e', 'SPRING_DATASOURCE_PASSWORD=55555555555555555555555555555555')
        Invoke-DockerCheck -Name 'migrator-cli-mongo' -Arguments (@('run', '--rm',
            '--network', $network) + $mysqlSettings + @('-e',
            "SPRING_MONGODB_URI=mongodb://${mongoName}:27017/domain_contract_cli", $migratorImage, 'mongo'))
        Invoke-DockerCheck -Name 'migrator-cli-neo4j' -Arguments (@('run', '--rm',
            '--network', $network) + $mysqlSettings + @('-e', "NEO4J_URI=bolt://${neo4jName}:7687",
            '-e', 'NEO4J_USER=neo4j', '-e', 'NEO4J_PASSWORD=domain-contract-password',
            $migratorImage, 'neo4j'))
    }
    Write-Host "Verification passed. Reports: $reportRoot"
} finally {
    # Every name is generated for this invocation; no existing projects/volumes are addressed.
    $ErrorActionPreference = 'Continue'
    foreach ($container in $containers) { & docker stop $container *> $null }
    if ($composeStarted) {
        & docker @composeArguments down --volumes --remove-orphans 2>&1 |
            ForEach-Object { $_.ToString() } |
            Tee-Object -FilePath (Join-Path $reportRoot 'cleanup.log')
    }
    if ($cacheCreated) { & docker volume rm $cacheName *> $null }
    foreach ($image in $imagesCreated) { & docker image rm $image *> $null }
}
