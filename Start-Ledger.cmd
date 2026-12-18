@echo off
setlocal
cd /d "%~dp0"
where java >nul 2>nul
if errorlevel 1 (
 echo Java 21 or newer is needed. Check java -version in PowerShell.
 pause
 exit /b 1
)
echo Starting Ledger. Keep this window open. Press Ctrl+C to stop.
echo If your browser does not open, go to http://127.0.0.1:8080
start "" /b powershell.exe -NoProfile -Command "for ($i=0;$i -lt 60;$i++) { Start-Sleep -Seconds 1; try { $r=Invoke-WebRequest -UseBasicParsing -TimeoutSec 2 'http://127.0.0.1:8080/'; if($r.Content -match 'Ledger'){Start-Process 'http://127.0.0.1:8080/'; break} } catch {} }"
java -jar ledger.jar
if errorlevel 1 pause
