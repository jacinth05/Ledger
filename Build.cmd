@echo off
setlocal
cd /d "%~dp0frontend"
call npm ci || goto fail
call npm test || goto fail
call npm run build || goto fail
cd /d "%~dp0backend"
if exist src\main\resources\static rmdir /s /q src\main\resources\static
xcopy /e /i /y ..\frontend\dist src\main\resources\static >nul || goto fail
call mvnw.cmd clean verify || goto fail
copy /y target\ledger.jar ..\ledger.jar || goto fail
echo Build complete. Run Start-Ledger.cmd
exit /b 0
:fail
echo Build failed. See errors above.
exit /b 1
