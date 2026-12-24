@echo off
cd /d "%~dp0"
node -e "const [a,b]=process.versions.node.split('.').map(Number);process.exit(a>22||a===22&&b>=9?0:1)"
if errorlevel 1 (
 echo Install Node.js 22.9 or newer and try again.
 pause
 exit /b 1
)
if not exist node_modules\@smartspectra\node-sdk\package.json (
 call npm ci --no-audit --no-fund
 if errorlevel 1 goto fail
)
if not exist .env (
 copy .env.example .env
 echo Add your private Presage key after the equals sign and save.
 start "" /wait notepad.exe .env
)
call npm run check
if errorlevel 1 goto fail
echo Once the server starts, open http://127.0.0.1:4188
call npm start
:fail
pause
