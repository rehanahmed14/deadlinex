@echo off
cd /d "%~dp0"
set DB_PASSWORD=DeadlineX@2026
echo Starting DeadlineX on http://localhost:8085/index.html ...
java -jar backend\target\deadlinex-backend-1.0.0.jar --server.port=8085
pause
