@echo off
rem =====================================================================
rem  StorePro POS - Lanza empaquetar-windows.ps1 sin cambiar la politica
rem  de ejecucion de PowerShell del equipo.
rem  Uso:  scripts\empaquetar-windows.bat [exe^|msi^|app-image]
rem  Antes defina JAVAFX_JMODS y MYSQL_JAR (ver empaquetar-windows.ps1).
rem =====================================================================
setlocal
set "TIPO=%~1"
if "%TIPO%"=="" set "TIPO=exe"
powershell -NoProfile -ExecutionPolicy Bypass -File "%~dp0empaquetar-windows.ps1" -Tipo %TIPO%
exit /b %ERRORLEVEL%
