@echo off
setlocal
cd /d "%~dp0"
if "%~1"=="" (
  echo Uso: montar.bat entrada.tam objeto.tam
  exit /b 2
)
set "JAVA=java"
if defined JAVA_HOME set "JAVA=%JAVA_HOME%\bin\java.exe"
"%JAVA%" -cp "build;lib\Triangle-2.1.jar" Assembler "%~1" "%~2"
exit /b %errorlevel%
