# Run from the repository root. -Start creates missing local secrets and starts Compose.
param([string]$ProjectName = "mandatory_db_final", [switch]$Start)
# Uses local development credentials only. No existing data is deleted or modified.
$ErrorActionPreference = 'Stop'
$baseUrl = 'http://localhost:8080'

# Do not replace existing credentials. Generate only missing or example values.
if ($Start) {
    if (-not (Test-Path .env)) { Copy-Item .env.example .env }
    $envLines = @(Get-Content .env)
    foreach ($key in @('APP_DB_PASSWORD','MIGRATION_DB_PASSWORD','BACKUP_DB_PASSWORD','ADMIN_DB_PASSWORD','READONLY_DB_PASSWORD','RESTRICTED_DB_PASSWORD')) {
        $line = $envLines | Where-Object { $_ -match "^$key=" } | Select-Object -First 1
        if (-not $line -or $line -eq "$key=replace_with_random_value" -or $line -eq "$key=") {
            $bytes = New-Object byte[] 32
            $rng = [System.Security.Cryptography.RandomNumberGenerator]::Create()
            try { $rng.GetBytes($bytes) } finally { $rng.Dispose() }
            $secret = [BitConverter]::ToString($bytes).Replace('-', '').ToLowerInvariant()
            $envLines = @($envLines | Where-Object { $_ -notmatch "^$key=" }) + "$key=$secret"
        }
    }
    Set-Content -Path .env -Value $envLines -Encoding ASCII
    & docker compose -p $ProjectName up -d --build --remove-orphans
    if ($LASTEXITCODE -ne 0) { throw 'Docker startup failed. See the service logs above.' }
}
$secrets = @{}
Get-Content .env | ForEach-Object {
    if ($_ -match '^([A-Z_]+)=(.*)$') { $secrets[$Matches[1]] = $Matches[2] }
}


function Assert-Result {
    param([bool]$Condition, [string]$Message)
    if (-not $Condition) { throw $Message }
}

function Invoke-Database {
    param([string]$DatabaseUser, [string]$Password, [string]$Sql, [switch]$ExpectDenied)
    # Windows PowerShell can represent native stderr as ErrorRecord objects.
    $ErrorActionPreference = 'Continue'
    $output = & docker compose -p $ProjectName exec -T -e "MYSQL_PWD=$Password" mysql mysql --batch --skip-column-names "--user=$DatabaseUser" --database=mandatory_db "--execute=$Sql" 2>&1
    $exitCode = $LASTEXITCODE
    $result = ($output | ForEach-Object { $_.ToString() }) -join "`n"
    if ($ExpectDenied) {
        if ($exitCode -eq 0 -or $result -notmatch 'ERROR (1142|1143|1370)\b') {
            throw "Expected a permission denial for $DatabaseUser. Exit code: $exitCode. Output: $result"
        }
        return
    }
    if ($exitCode -ne 0) { throw "SQL failed for ${DatabaseUser}: $result" }
    return $result.Trim()
}

function Assert-BadRequest {
    param([string]$Path)
    try {
        $null = Invoke-RestMethod -Uri "$baseUrl$Path" -TimeoutSec 15
    } catch {
        if ($_.Exception.Response -and [int]$_.Exception.Response.StatusCode -eq 400) { return }
        throw
    }
    throw "Expected HTTP 400 for $Path"
}

# Wait for the backend, not just its container, to become ready.
$ready = $false
for ($attempt = 0; $attempt -lt 45; $attempt++) {
    try {
        $health = Invoke-RestMethod -Uri "$baseUrl/health" -TimeoutSec 3
        if ($health.db -eq 1) { $ready = $true; break }
    } catch { }
    Start-Sleep -Seconds 2
}
Assert-Result $ready 'Backend did not become ready. Check docker compose logs --tail=60 backend.'
Write-Host 'PASS: backend and database connection'

$testSuffix = [Guid]::NewGuid().ToString('N')
$runtimePassword = $secrets['APP_DB_PASSWORD']
$adminPassword = $secrets['ADMIN_DB_PASSWORD']
$readonlyPassword = $secrets['READONLY_DB_PASSWORD']
$restrictedPassword = $secrets['RESTRICTED_DB_PASSWORD']

# Validate auth permissions without committing any test user.
$authSql = "START TRANSACTION; INSERT INTO AppUser (username, email, password_hash, app_role, is_active) VALUES ('verify_$testSuffix', 'verify_$testSuffix@example.invalid', 'temporary-test-value', 'USER', TRUE); SELECT COUNT(*) FROM AppUser WHERE email = 'verify_$testSuffix@example.invalid' AND is_active = TRUE AND password_hash = 'temporary-test-value' AND app_role = 'USER'; UPDATE AppUser SET is_active = FALSE WHERE email = 'verify_$testSuffix@example.invalid' AND is_active = TRUE; SELECT ROW_COUNT(); ROLLBACK;"
$authResult = Invoke-Database app $runtimePassword $authSql
Assert-Result ((($authResult -split '\r?\n') -join ',') -eq '1,1') 'Backend account could not perform its expected authentication operations.'
Invoke-Database app $runtimePassword 'SELECT * FROM MovieAudit LIMIT 1;' -ExpectDenied
Invoke-Database app $runtimePassword "UPDATE AppUser SET app_role = 'ADMIN' WHERE user_id = -1;" -ExpectDenied
Invoke-Database app $runtimePassword 'DELETE FROM AppUser WHERE user_id = -1;' -ExpectDenied
Write-Host 'PASS: backend least-privilege account (including authentication SQL)'

$null = Invoke-Database database_admin $adminPassword 'CREATE TEMPORARY TABLE PrivilegeVerification (id INT); DROP TEMPORARY TABLE PrivilegeVerification;'
$null = Invoke-Database database_readonly $readonlyPassword 'SELECT movie_id FROM Movie LIMIT 1;'
Invoke-Database database_readonly $readonlyPassword 'DELETE FROM Movie WHERE movie_id = -1;' -ExpectDenied
$null = Invoke-Database database_restricted $restrictedPassword 'SELECT * FROM PublicAppUsers LIMIT 1; SELECT * FROM PublicMovieCatalog LIMIT 1;'
Invoke-Database database_restricted $restrictedPassword 'SELECT email, password_hash FROM AppUser LIMIT 1;' -ExpectDenied
Invoke-Database database_restricted $restrictedPassword 'SELECT budget, revenue FROM Movie LIMIT 1;' -ExpectDenied
Invoke-Database database_restricted $restrictedPassword 'SELECT * FROM MovieAudit LIMIT 1;' -ExpectDenied
Write-Host 'PASS: administrator, read-only and restricted accounts'

# Exercise each collection endpoint with a non-empty page and invalid input.
$movies = Invoke-RestMethod -Uri "$baseUrl/movies?size=1" -TimeoutSec 15
Assert-Result (@($movies.content).Count -eq 1) 'Movie pagination returned an unexpected number of records.'
$ratings = @(Invoke-RestMethod -Uri "$baseUrl/movies/ratings?size=1" -TimeoutSec 15 | ForEach-Object { $_ })
$nextRatings = @(Invoke-RestMethod -Uri "$baseUrl/movies/ratings?size=1&page=1" -TimeoutSec 15 | ForEach-Object { $_ })
Assert-Result (@($ratings).Count -eq 1 -and @($nextRatings).Count -eq 1 -and $ratings[0].movie_id -ne $nextRatings[0].movie_id) 'Ratings pagination failed.'
$genre = Invoke-Database database_restricted $restrictedPassword 'SELECT g.name FROM Genre g JOIN MovieGenre mg ON g.genre_id = mg.genre_id GROUP BY g.genre_id, g.name HAVING COUNT(*) >= 2 ORDER BY g.genre_id LIMIT 1;'
Assert-Result (-not [string]::IsNullOrWhiteSpace($genre)) 'Verification requires a genre with at least two movies (provided by the seed data).'
$encodedGenre = [Uri]::EscapeDataString($genre)
$genreMovies = @(Invoke-RestMethod -Uri "$baseUrl/movies/genre/${encodedGenre}?size=1" -TimeoutSec 15 | ForEach-Object { $_ })
$nextGenreMovies = @(Invoke-RestMethod -Uri "$baseUrl/movies/genre/${encodedGenre}?size=1&page=1" -TimeoutSec 15 | ForEach-Object { $_ })
Assert-Result (@($genreMovies).Count -eq 1 -and @($nextGenreMovies).Count -eq 1 -and $genreMovies[0].movie_id -ne $nextGenreMovies[0].movie_id) 'Genre pagination failed.'
Assert-BadRequest '/movies/ratings?size=101'
Assert-BadRequest "/movies/genre/${encodedGenre}?page=-1"
Assert-BadRequest '/movies/-1/average-rating'
Write-Host 'PASS: paginated API and input validation'

# Create, update and delete only a uniquely named verification movie.
$movieId = $null
$deleted = $false
$originalTitle = "Audit verification $testSuffix"
$updatedTitle = "Updated audit verification $testSuffix"
try {
    $body = @{ title = $originalTitle; description = 'Verification'; releaseDate = '2026-01-01'; runtimeMinutes = 120 } | ConvertTo-Json -Compress
    $movie = Invoke-RestMethod -Method Post -Uri "$baseUrl/movies" -ContentType 'application/json' -Body $body -TimeoutSec 15
    $movieId = [int]$movie.movieId
    Assert-Result ($movieId -gt 0) 'Create movie did not return a valid ID.'
    $details = @(Invoke-RestMethod -Uri "$baseUrl/movies/$movieId/details" -TimeoutSec 15 | ForEach-Object { $_ })
    Assert-Result ($details[0].title -eq $originalTitle) 'Stored movie details procedure returned unexpected data.'
    $average = Invoke-RestMethod -Uri "$baseUrl/movies/$movieId/average-rating" -TimeoutSec 15
    Assert-Result ($null -ne $average -and [double]$average -eq 0) 'Stored average rating function returned unexpected data.'
    $body = @{ title = $updatedTitle; description = 'Verification'; releaseDate = '2026-01-01'; runtimeMinutes = 130 } | ConvertTo-Json -Compress
    $updated = Invoke-RestMethod -Method Put -Uri "$baseUrl/movies/$movieId" -ContentType 'application/json' -Body $body -TimeoutSec 15
    Assert-Result ($updated.title -eq $updatedTitle) 'Update movie returned unexpected data.'
    $null = Invoke-RestMethod -Method Delete -Uri "$baseUrl/movies/$movieId" -TimeoutSec 15
    $deleted = $true
    $auditSql = "SELECT COUNT(*) FROM MovieAudit WHERE movie_id = $movieId AND changed_by LIKE 'app@%' AND ((action_type = 'INSERT' AND old_data IS NULL AND JSON_UNQUOTE(JSON_EXTRACT(new_data, '$.title')) = '$originalTitle') OR (action_type = 'UPDATE' AND JSON_UNQUOTE(JSON_EXTRACT(old_data, '$.title')) = '$originalTitle' AND JSON_UNQUOTE(JSON_EXTRACT(new_data, '$.title')) = '$updatedTitle') OR (action_type = 'DELETE' AND new_data IS NULL AND JSON_UNQUOTE(JSON_EXTRACT(old_data, '$.title')) = '$updatedTitle'));"
    $auditResult = Invoke-Database database_admin $adminPassword $auditSql
    Assert-Result ($auditResult -eq '3') 'Expected three matching audit records attributed to app.'
    $remainingMovie = Invoke-Database database_admin $adminPassword "SELECT COUNT(*) FROM Movie WHERE movie_id = $movieId;"
    Assert-Result ($remainingMovie -eq '0') 'Verification movie was not deleted.'
} finally {
    if ($movieId -gt 0 -and -not $deleted) {
        try { $null = Invoke-RestMethod -Method Delete -Uri "$baseUrl/movies/$movieId" -TimeoutSec 15 }
        catch { Write-Warning "Could not clean up verification movie ID $movieId. Check it manually." }
    }
}
Write-Host 'PASS: API CRUD, stored routines, and all three audit triggers'

# Prove that an audit record and its corresponding movie are rolled back together.
$rollbackSql = "START TRANSACTION; INSERT INTO Movie (title, runtime_minutes) VALUES ('Rollback verification $testSuffix', 120); SET @verification_movie_id = LAST_INSERT_ID(); SELECT COUNT(*) FROM Movie WHERE movie_id = @verification_movie_id; SELECT COUNT(*) FROM MovieAudit WHERE movie_id = @verification_movie_id AND action_type = 'INSERT'; ROLLBACK; SELECT COUNT(*) FROM Movie WHERE movie_id = @verification_movie_id; SELECT COUNT(*) FROM MovieAudit WHERE movie_id = @verification_movie_id;"
$rollbackResult = Invoke-Database database_admin $adminPassword $rollbackSql
Assert-Result ((($rollbackResult -split '\r?\n') -join ',') -eq '1,1,0,0') "Rollback verification failed: $rollbackResult"
Write-Host 'PASS: atomic transaction and audit rollback'
$objects = Invoke-Database database_admin $adminPassword "SELECT COUNT(*) FROM information_schema.TRIGGERS WHERE TRIGGER_SCHEMA = 'mandatory_db' AND TRIGGER_NAME IN ('review_before_update','movie_after_insert','movie_after_update','movie_after_delete'); SELECT COUNT(*) FROM information_schema.EVENTS WHERE EVENT_SCHEMA = 'mandatory_db' AND EVENT_NAME = 'cleanup_watched_movies';"
Assert-Result ((($objects -split '\r?\n') -join ',') -eq '4,1') 'Expected triggers and scheduled event are missing.'
Write-Host 'PASS: required triggers and scheduled event exist'
Write-Host 'All 07/08 verification checks passed. Only the three demonstration audit records remain.'
