<#
=====================================================================
 StorePro POS - Instalador para Windows (.exe o .msi) con jpackage
---------------------------------------------------------------------
 Uso (PowerShell):
   $env:JAVAFX_JMODS = "C:\javafx-jmods-26.0.2"
   $env:MYSQL_JAR    = "C:\libs\mysql-connector-j-9.3.0.jar"
   .\scripts\empaquetar-windows.ps1 -Tipo exe      # o msi, o app-image

 O con doble clic / desde cmd: scripts\empaquetar-windows.bat exe

 Requisitos:
   - JDK 25 (Temurin) con jpackage. Se usa JAVA_HOME o el java del PATH.
   - JavaFX jmods para Windows x64: https://gluonhq.com/products/javafx/
   - mysql-connector-j-9.x.jar: https://dev.mysql.com/downloads/connector/j/
   - WiX Toolset (3.14 o 4/5) para generar .exe o .msi: https://wixtoolset.org
     (no hace falta para -Tipo app-image).

 Icono: src\resources\images\storepro.ico (se pasa a jpackage con --icon).

 Variables opcionales: STOREPRO_VERSION (por defecto 1.0.0)

 Resultado: dist\StorePro POS-<version>.exe (o .msi)
 Se instala por usuario (sin permisos de administrador), con acceso en el menu
 Inicio y en el escritorio. Lleva su propio Java y JavaFX.
=====================================================================
#>
param(
    [ValidateSet("exe", "msi", "app-image")]
    [string]$Tipo = "exe"
)

$ErrorActionPreference = "Stop"

function Fallar([string]$mensaje) {
    Write-Host "ERROR: $mensaje" -ForegroundColor Red
    exit 1
}

$Raiz = (Resolve-Path (Join-Path $PSScriptRoot "..")).Path
$Version = if ($env:STOREPRO_VERSION) { $env:STOREPRO_VERSION } else { "1.0.0" }
$Nombre = "StorePro POS"
$ClasePrincipal = "com.storepro.MainLauncher"
# GUID fijo: permite que una version nueva reemplace a la anterior al instalarla.
$UpgradeUuid = "6f1d3c2a-8b4e-4f7a-9c1d-2e5b7a9c3f10"
$Modulos = "javafx.controls,javafx.fxml,java.sql,java.naming,java.desktop,java.prefs,java.management,java.logging,java.xml,java.scripting,jdk.unsupported,jdk.localedata,jdk.charsets"

# --- JDK -------------------------------------------------------------
if ($env:JAVA_HOME) {
    $JdkBin = Join-Path $env:JAVA_HOME "bin"
} else {
    $java = Get-Command java.exe -ErrorAction SilentlyContinue
    if (-not $java) { Fallar "No se encontro Java. Instale Temurin 25 o defina JAVA_HOME." }
    $JdkBin = Split-Path $java.Source
}
foreach ($h in @("javac.exe", "jar.exe", "jpackage.exe")) {
    if (-not (Test-Path (Join-Path $JdkBin $h))) { Fallar "Falta $h en $JdkBin (se necesita un JDK 25 completo)." }
}
$Javac = Join-Path $JdkBin "javac.exe"
$Jar = Join-Path $JdkBin "jar.exe"
$Jpackage = Join-Path $JdkBin "jpackage.exe"

# --- Dependencias ----------------------------------------------------
if (-not $env:JAVAFX_JMODS) { Fallar "Defina JAVAFX_JMODS con la carpeta de los JavaFX jmods (contiene javafx.controls.jmod)." }
if (-not (Test-Path (Join-Path $env:JAVAFX_JMODS "javafx.controls.jmod"))) { Fallar "No se encontro javafx.controls.jmod en: $($env:JAVAFX_JMODS)" }
if (-not $env:MYSQL_JAR -or -not (Test-Path $env:MYSQL_JAR)) { Fallar "Defina MYSQL_JAR con la ruta de mysql-connector-j-*.jar." }

# Icono del .exe/.msi y de los accesos directos (formato .ico). Sin el, jpackage usa
# el icono generico de Java.
$Icono = Join-Path $Raiz "src\resources\images\storepro.ico"
if (-not (Test-Path $Icono)) {
    Write-Host "AVISO: no se encontro $Icono; el instalador usara el icono generico de Java." -ForegroundColor Yellow
}

if ($Tipo -ne "app-image") {
    $wix3 = Get-Command candle.exe -ErrorAction SilentlyContinue
    $wix4 = Get-Command wix.exe -ErrorAction SilentlyContinue
    if (-not $wix3 -and -not $wix4) {
        Fallar "Para generar .$Tipo se necesita WiX Toolset en el PATH (candle.exe o wix.exe). Instalelo desde https://wixtoolset.org o use -Tipo app-image."
    }
}

$Build = Join-Path $Raiz "build"
$Dist = Join-Path $Raiz "dist"
$Classes = Join-Path $Build "classes"
$Entrada = Join-Path $Build "input"

Write-Host "==> Limpiando $Build"
if (Test-Path $Build) { Remove-Item -Recurse -Force $Build }
New-Item -ItemType Directory -Force -Path $Classes, $Entrada, $Dist | Out-Null

Write-Host "==> Compilando (Java 25, UTF-8)"
# Archivo de argumentos en UTF-8 SIN BOM, rutas entre comillas y con "/" (en un archivo
# de argumentos de javac la barra invertida es un caracter de escape).
$fuentes = Get-ChildItem -Path (Join-Path $Raiz "src") -Recurse -Filter *.java |
        ForEach-Object { '"' + ($_.FullName -replace '\\', '/') + '"' }
$listaFuentes = Join-Path $Build "fuentes.txt"
[System.IO.File]::WriteAllLines($listaFuentes, [string[]]$fuentes, (New-Object System.Text.UTF8Encoding $false))
& $Javac -encoding UTF-8 --release 25 -Xlint:all `
    --module-path $env:JAVAFX_JMODS --add-modules javafx.controls,javafx.fxml `
    -cp $env:MYSQL_JAR -d $Classes "@$listaFuentes"
if ($LASTEXITCODE -ne 0) { Fallar "La compilacion fallo." }

Write-Host "==> Copiando recursos (FXML, CSS) y la plantilla de configuracion"
Copy-Item -Recurse -Force (Join-Path $Raiz "src\resources\*") $Classes
# Los iconos de instalador (.icns/.ico) solo los usa jpackage: no van dentro del jar.
Remove-Item -Force -ErrorAction SilentlyContinue (Join-Path $Classes "images\*.icns"), (Join-Path $Classes "images\*.ico")
# Solo la plantilla: config.properties (con credenciales reales) NUNCA entra al instalador.
Copy-Item -Force (Join-Path $Raiz "config.properties.example") (Join-Path $Classes "config.properties.example")
if (Test-Path (Join-Path $Classes "config.properties")) { Fallar "config.properties no debe empaquetarse." }

Write-Host "==> Creando storepro.jar"
& $Jar --create --file (Join-Path $Entrada "storepro.jar") --main-class $ClasePrincipal -C $Classes .
if ($LASTEXITCODE -ne 0) { Fallar "No se pudo crear storepro.jar." }
Copy-Item -Force $env:MYSQL_JAR $Entrada

$argumentos = @(
    "--type", $Tipo,
    "--name", $Nombre,
    "--app-version", $Version,
    "--vendor", "StorePro",
    "--description", "Punto de venta para bodegas y minimarkets",
    "--input", $Entrada,
    "--main-jar", "storepro.jar",
    "--main-class", $ClasePrincipal,
    "--module-path", $env:JAVAFX_JMODS,
    "--add-modules", $Modulos,
    "--java-options", "-Dfile.encoding=UTF-8",
    "--java-options", "--enable-native-access=javafx.graphics",
    "--dest", $Dist
)
if ($Tipo -ne "app-image") {
    $argumentos += @(
        "--win-menu", "--win-menu-group", "StorePro",
        "--win-shortcut", "--win-shortcut-prompt",
        "--win-dir-chooser",
        "--win-per-user-install",
        "--win-upgrade-uuid", $UpgradeUuid
    )
}
if (Test-Path $Icono) { $argumentos += @("--icon", $Icono) }

Write-Host "==> Generando $Tipo con jpackage (puede tardar un par de minutos)"
& $Jpackage @argumentos
if ($LASTEXITCODE -ne 0) { Fallar "jpackage no pudo generar el instalador." }

Write-Host ""
Write-Host "Listo. Archivos en ${Dist}:" -ForegroundColor Green
Get-ChildItem $Dist | ForEach-Object { Write-Host "  $($_.Name)" }
Write-Host ""
Write-Host "La configuracion de la app instalada va en:"
Write-Host "  %APPDATA%\StorePro\config.properties"
Write-Host "(Al primer inicio sin configuracion, StorePro deja ahi una plantilla para completar)."
