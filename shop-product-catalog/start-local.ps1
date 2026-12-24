param([switch]$Build)

# I comandi nativi (mysqladmin/mysql/mvnw) scrivono avvisi su stderr: non vanno
# trattati come errori terminanti. Le verifiche usano esplicitamente throw/$LASTEXITCODE.
$ErrorActionPreference = 'Continue'

$projectDir = $PSScriptRoot
$workspaceDir = Split-Path -Parent $projectDir
$ordersDir = Join-Path $workspaceDir 'shop404-cart-orders'
$tomcatDir = Join-Path $projectDir '.local\apache-tomcat-11.0.29'
$mysqlHome = 'C:\Program Files\MySQL\MySQL Server 8.0'
$mysqlBin = Join-Path $mysqlHome 'bin'
$dataDir = Join-Path $projectDir '.local\mysql-data'
$ordersPropertiesPath = Join-Path $ordersDir 'src\main\resources\application.properties'
$catalogLocalContextPath = Join-Path $projectDir '.local\context.xml'
$secretsPath = Join-Path $projectDir '.local\local-secrets.properties'
$baseUrl = 'http://127.0.0.1:8081/shop404-product-catalog'
$ordersBaseUrl = 'http://127.0.0.1:8080'
$warFile = Join-Path $projectDir 'target\shop404-product-catalog.war'
$ordersJar = Join-Path $ordersDir 'target\shop404-cart-orders-0.0.1-SNAPSHOT.jar'

function Read-Properties([string]$path) {
    $values = @{}
    if (-not (Test-Path -LiteralPath $path)) { return $values }
    Get-Content -LiteralPath $path -Encoding UTF8 | ForEach-Object {
        if ($_ -match '^\s*([^#=]+)\s*=\s*(.*)$') { $values[$matches[1].Trim()] = $matches[2].Trim() }
    }
    return $values
}

if (-not $env:JAVA_HOME) { $env:JAVA_HOME = 'C:\Program Files\Java\jdk-27' }
if (-not (Test-Path (Join-Path $env:JAVA_HOME 'bin\java.exe'))) { throw 'JAVA_HOME non punta a un JDK installato.' }

function Stop-LocalService([int]$port, [string]$expectedPattern) {
    $listener = Get-NetTCPConnection -State Listen -LocalPort $port -ErrorAction SilentlyContinue | Select-Object -First 1
    if (-not $listener) { return }
    $process = Get-CimInstance Win32_Process -Filter "ProcessId=$($listener.OwningProcess)" -ErrorAction SilentlyContinue
    if ($process -and $process.CommandLine -and $process.CommandLine -like "*$expectedPattern*") {
        Stop-Process -Id $listener.OwningProcess -Force -ErrorAction SilentlyContinue
        Start-Sleep -Seconds 2
    }
}

if ($Build) {
    # Su Windows i jar/WAR in esecuzione bloccano clean/package: fermare solo i
    # processi locali riconosciuti (Spring di questo progetto e Tomcat in .local).
    Stop-LocalService 8080 'shop404-cart-orders-0.0.1-SNAPSHOT.jar'
    Stop-LocalService 8081 $tomcatDir

    Write-Output 'Build shop-product-catalog...'
    Push-Location $projectDir
    try {
        & (Join-Path $projectDir 'mvnw.cmd') -q -DskipTests clean package
        if ($LASTEXITCODE -ne 0) { throw 'Build di shop-product-catalog non riuscita.' }
    } finally { Pop-Location }

    Write-Output 'Build shop404-cart-orders...'
    Push-Location $ordersDir
    try {
        & (Join-Path $ordersDir 'mvnw.cmd') -q -DskipTests clean package
        if ($LASTEXITCODE -ne 0) { throw 'Build di shop404-cart-orders non riuscita.' }
    } finally { Pop-Location }
}

function Resolve-SpringValue([string]$value) {
    if ($value -match '^\$\{([^:}]+)(?::(.*))?\}$') {
        $name = $matches[1]
        $default = if ($matches.Count -gt 2) { $matches[2] } else { '' }
        $envValue = [Environment]::GetEnvironmentVariable($name)
        if ($envValue) { return $envValue }
        return $default
    }
    return $value
}

$orders = Read-Properties $ordersPropertiesPath
[xml]$context = Get-Content -Raw -LiteralPath $catalogLocalContextPath
$catalog = $context.Context.Resource
$adminUser = ($context.Context.Environment | Where-Object name -eq 'adminUsername').value
$adminPassword = ($context.Context.Environment | Where-Object name -eq 'adminPassword').value
$ordersUser = Resolve-SpringValue $orders['spring.datasource.username']
$secrets = Read-Properties $secretsPath
$ordersPassword = $env:SHOP404_ORDERS_DB_PASSWORD
if (-not $ordersPassword) { $ordersPassword = $secrets['shop404.orders.db.password'] }
if (-not $ordersPassword) { $ordersPassword = Resolve-SpringValue $orders['spring.datasource.password'] }
$env:SHOP404_ORDERS_DB_PASSWORD = $ordersPassword
$internalToken = $env:SHOP404_CATALOG_INTERNAL_TOKEN
if (-not $internalToken) { $internalToken = $secrets['shop404.catalog.internal-token'] }
$generatedInternalToken = $false
if (-not $internalToken) {
    $randomBytes = New-Object byte[] 32
    $random = [System.Security.Cryptography.RandomNumberGenerator]::Create()
    try { $random.GetBytes($randomBytes) } finally { $random.Dispose() }
    $internalToken = [Convert]::ToBase64String($randomBytes).TrimEnd('=').Replace('+', '-').Replace('/', '_')
    if (-not (Test-Path -LiteralPath $secretsPath)) {
        New-Item -ItemType File -Path $secretsPath -Force | Out-Null
    }
    Add-Content -LiteralPath $secretsPath -Value "shop404.catalog.internal-token=$internalToken" -Encoding UTF8
    $generatedInternalToken = $true
}
$env:SHOP404_CATALOG_INTERNAL_TOKEN = $internalToken
if ($generatedInternalToken -and -not $Build) {
    Stop-LocalService 8080 'shop404-cart-orders-0.0.1-SNAPSHOT.jar'
    Stop-LocalService 8081 $tomcatDir
}
$rootUser = $env:SHOP404_MYSQL_ROOT_USER
if (-not $rootUser) { $rootUser = $secrets['mysql.root.user'] }
$rootPassword = $env:SHOP404_MYSQL_ROOT_PASSWORD
if (-not $rootPassword) { $rootPassword = $secrets['mysql.root.password'] }

foreach ($required in @($ordersPropertiesPath, $catalogLocalContextPath, $tomcatDir, $warFile, $ordersJar)) {
    if (-not (Test-Path -LiteralPath $required)) { throw "Configurazione o artefatto mancante: $required" }
}
if (-not $rootUser -or -not $rootPassword) {
    throw 'Credenziali root MySQL mancanti: impostare SHOP404_MYSQL_ROOT_USER/SHOP404_MYSQL_ROOT_PASSWORD oppure .local\local-secrets.properties.'
}
if (-not $catalog.username -or -not $catalog.password -or -not $ordersUser -or -not $ordersPassword -or -not $adminUser -or -not $adminPassword) {
    throw 'Completa le credenziali in application.properties e in .local\context.xml.'
}

$mysqlAdmin = Join-Path $mysqlBin 'mysqladmin.exe'
$mysqlClient = Join-Path $mysqlBin 'mysql.exe'
$mysqlServer = Join-Path $mysqlBin 'mysqld.exe'
$mysqlRootArgs = @("--user=$rootUser", "--password=$rootPassword", '--protocol=TCP', '--host=127.0.0.1', '--port=3306')
& $mysqlAdmin @mysqlRootArgs --connect-timeout=2 ping 2>$null | Out-Null
if ($LASTEXITCODE -ne 0) {
    $args = '--no-defaults --basedir="' + $mysqlHome + '" --datadir="' + $dataDir + '" --port=3306 --bind-address=127.0.0.1 --mysqlx=0'
    Start-Process -FilePath $mysqlServer -ArgumentList $args -WindowStyle Hidden `
        -RedirectStandardOutput (Join-Path $projectDir '.local\mysqld-out.log') `
        -RedirectStandardError (Join-Path $projectDir '.local\mysqld-error.log') | Out-Null
    $ready = $false
    for ($i = 0; $i -lt 30; $i++) {
        Start-Sleep -Seconds 1
        & $mysqlAdmin @mysqlRootArgs --connect-timeout=2 ping 2>$null | Out-Null
        if ($LASTEXITCODE -eq 0) { $ready = $true; break }
    }
    if (-not $ready) { throw 'MySQL locale non si e avviato; controlla .local\mysqld-error.log.' }
}

$provision = @"
CREATE DATABASE IF NOT EXISTS shop404_product_catalog CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;
CREATE USER IF NOT EXISTS '$($catalog.username)'@'localhost' IDENTIFIED BY '$($catalog.password)';
ALTER USER '$($catalog.username)'@'localhost' IDENTIFIED BY '$($catalog.password)';
GRANT SELECT, INSERT, UPDATE, DELETE ON shop404_product_catalog.* TO '$($catalog.username)'@'localhost';
CREATE DATABASE IF NOT EXISTS shop404_cart_orders CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;
CREATE USER IF NOT EXISTS '$ordersUser'@'localhost' IDENTIFIED BY '$ordersPassword';
ALTER USER '$ordersUser'@'localhost' IDENTIFIED BY '$ordersPassword';
GRANT SELECT, INSERT, UPDATE, DELETE, CREATE, INDEX, REFERENCES ON shop404_cart_orders.* TO '$ordersUser'@'localhost';
FLUSH PRIVILEGES;
"@
$utf8 = [System.Text.Encoding]::UTF8
$provisionResources = Join-Path $projectDir 'src\main\resources\sql'
$provision += "`n" + [System.IO.File]::ReadAllText((Join-Path $provisionResources 'schema.sql'), $utf8)
$provision += "`n" + [System.IO.File]::ReadAllText((Join-Path $provisionResources 'seed.sql'), $utf8)
$provision += "`nUSE shop404_cart_orders;`nSET NAMES utf8mb4 COLLATE utf8mb4_0900_ai_ci;`n" + [System.IO.File]::ReadAllText((Join-Path $ordersDir 'src\main\resources\schema.sql'), $utf8)

# Passare lo script tramite file e redirectStandardInput evita che la pipeline di
# Windows PowerShell converta i caratteri UTF-8 (es. "caffè") in "?".
$provisionFile = Join-Path $projectDir '.local\provision.sql'
$provisionOut = Join-Path $projectDir '.local\provision-out.log'
$provisionErr = Join-Path $projectDir '.local\provision-error.log'
[System.IO.File]::WriteAllText($provisionFile, $provision, (New-Object System.Text.UTF8Encoding($false)))
try {
    $mysqlProcess = Start-Process -FilePath $mysqlClient -ArgumentList ($mysqlRootArgs + @('--default-character-set=utf8mb4')) `
        -RedirectStandardInput $provisionFile -RedirectStandardOutput $provisionOut -RedirectStandardError $provisionErr `
        -NoNewWindow -Wait -PassThru
    if ($mysqlProcess.ExitCode -ne 0) {
        $detail = ''
        if (Test-Path -LiteralPath $provisionErr) { $detail = [System.IO.File]::ReadAllText($provisionErr, $utf8).Trim() }
        throw "Provisioning MySQL non riuscito: $detail"
    }
} finally {
    Remove-Item -LiteralPath $provisionFile -Force -ErrorAction SilentlyContinue
}

$externalContextDir = Join-Path $tomcatDir 'conf\Catalina\localhost'
if (-not (Test-Path -LiteralPath $externalContextDir)) { New-Item -ItemType Directory -Force -Path $externalContextDir | Out-Null }
Copy-Item -LiteralPath $catalogLocalContextPath -Destination (Join-Path $externalContextDir 'shop404-product-catalog.xml') -Force
$env:CATALINA_HOME = $tomcatDir
$env:CATALINA_BASE = $tomcatDir
$tomcatRunning = $true
try { $null = Invoke-WebRequest "$baseUrl/admin/login" -TimeoutSec 2 -UseBasicParsing } catch { $tomcatRunning = $false }
if (-not $tomcatRunning) {
    $exploded = Join-Path $tomcatDir 'webapps\shop404-product-catalog'
    if (Test-Path -LiteralPath $exploded) { Remove-Item -LiteralPath $exploded -Recurse -Force }
    Copy-Item -LiteralPath $warFile -Destination (Join-Path $tomcatDir 'webapps\shop404-product-catalog.war') -Force
    $env:CATALINA_TMPDIR = Join-Path $tomcatDir 'temp'
    Start-Process -FilePath $env:ComSpec -ArgumentList @('/c', ('"' + (Join-Path $tomcatDir 'bin\catalina.bat') + '" run')) -WorkingDirectory $tomcatDir -WindowStyle Hidden `
        -RedirectStandardOutput (Join-Path $tomcatDir 'logs\shop404-catalina-out.log') `
        -RedirectStandardError (Join-Path $tomcatDir 'logs\shop404-catalina-error.log') | Out-Null
}
$tomcatReady = $false
for ($i = 0; $i -lt 60; $i++) {
    Start-Sleep -Seconds 1
    try { $null = Invoke-WebRequest "$baseUrl/admin/login" -TimeoutSec 2 -UseBasicParsing; $tomcatReady = $true; break } catch { }
}
if (-not $tomcatReady) { throw 'Tomcat non ha pubblicato il catalogo.' }

$springRunning = $true
try { $null = Invoke-WebRequest "$ordersBaseUrl/api/catalog/categories" -TimeoutSec 2 -UseBasicParsing } catch { $springRunning = $false }
if (-not $springRunning) {
    $verificationDir = Join-Path $ordersDir '.verification'
    if (-not (Test-Path -LiteralPath $verificationDir)) { New-Item -ItemType Directory -Force -Path $verificationDir | Out-Null }
    Start-Process -FilePath (Join-Path $env:JAVA_HOME 'bin\java.exe') -ArgumentList @('-jar', $ordersJar) -WorkingDirectory $ordersDir -WindowStyle Hidden `
        -RedirectStandardOutput (Join-Path $verificationDir 'spring-local-out.log') `
        -RedirectStandardError (Join-Path $verificationDir 'spring-local-error.log') | Out-Null
}
$springReady = $false
for ($i = 0; $i -lt 60; $i++) {
    Start-Sleep -Seconds 1
    try { $null = Invoke-WebRequest "$ordersBaseUrl/api/catalog/categories" -TimeoutSec 2 -UseBasicParsing; $springReady = $true; break } catch { }
}
if (-not $springReady) { throw 'Spring non ha raggiunto il catalogo Jakarta.' }

$health = Invoke-WebRequest "$baseUrl/health/db" -TimeoutSec 5 -UseBasicParsing
$categories = Invoke-WebRequest "$baseUrl/api/categories" -TimeoutSec 5 -UseBasicParsing
[xml]$categoriesXml = $categories.Content
$proxy = Invoke-WebRequest "$ordersBaseUrl/api/catalog/products/random?category=elettronica&limit=1" -TimeoutSec 5 -UseBasicParsing
[xml]$proxyXml = $proxy.Content
$ui = Invoke-WebRequest "$ordersBaseUrl/" -TimeoutSec 5 -UseBasicParsing
$categoryCount = @($categoriesXml.categorie.categoria).Count
$proxyCount = @($proxyXml.prodotti.prodotto).Count
if ($health.StatusCode -ne 200 -or $categoryCount -lt 1 -or $proxyCount -ne 1 -or $ui.Content -notmatch 'Shop404') {
    throw 'Controlli DB/API/UI non superati.'
}
Write-Output "Stack pronto."
Write-Output "  UI Shop404 (Spring Boot): $ordersBaseUrl/"
Write-Output "  Catalogo Jakarta:         $baseUrl/"
Write-Output "  Admin catalogo:           $baseUrl/admin/login"
Write-Output "DB health=$($health.StatusCode), categorie=$categoryCount, proxy prodotti=$proxyCount."
