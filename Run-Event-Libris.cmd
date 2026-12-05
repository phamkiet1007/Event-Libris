@echo off
setlocal
pushd "%~dp0" || exit /b 1

docker info --format "{{.ServerVersion}}" >nul
if errorlevel 1 (
    echo Docker Engine is unavailable. Start Docker Desktop and try again.
    goto failed
)

if /I "%~1"=="stop" goto stop
if /I "%~1"=="status" goto status
if not "%~1"=="" (
    echo Usage: Run-Event-Libris.cmd [stop^|status]
    goto failed
)

if not exist ".env" (
    powershell.exe -NoLogo -NoProfile -Command "$ErrorActionPreference = 'Stop'; function Secret { $bytes = New-Object byte[] 32; $rng = [Security.Cryptography.RandomNumberGenerator]::Create(); try { $rng.GetBytes($bytes) } finally { $rng.Dispose() }; ([Convert]::ToBase64String($bytes)).TrimEnd('=').Replace('+','-').Replace('/','_') }; $config = Get-Content -LiteralPath 'docker/.env.example' -Raw; $config = $config.Replace('replace-with-a-strong-local-password',(Secret)).Replace('replace-with-a-strong-local-database-password',(Secret)).Replace('NOTIFICATION_LOOKUP_TOKEN=',('NOTIFICATION_LOOKUP_TOKEN=' + (Secret))).Replace('API_DOCS_ENABLED=false','API_DOCS_ENABLED=true'); New-Item -Path '.env' -ItemType File -Value $config | Out-Null"
    if errorlevel 1 goto failed
    echo Created .env with local credentials and enabled Swagger UI.
)

docker compose --env-file .env --profile email up --build --wait --wait-timeout 240
if errorlevel 1 (
    docker compose --env-file .env --profile email ps -a
    goto failed
)

echo Event-Libris is ready. Default URLs:
echo   Swagger UI     http://localhost:8080/swagger-ui.html
echo   Keycloak       http://localhost:8081
echo   Axon Dashboard http://localhost:18024
echo   Mailpit        http://localhost:8025
popd
exit /b 0

:stop
docker compose --env-file .env --profile email stop
set "exit_code=%errorlevel%"
popd
exit /b %exit_code%

:status
docker compose --env-file .env --profile email ps -a
set "exit_code=%errorlevel%"
popd
exit /b %exit_code%

:failed
echo Event-Libris could not complete the requested action.
popd
if not defined EVENT_LIBRIS_NO_PAUSE pause
exit /b 1
