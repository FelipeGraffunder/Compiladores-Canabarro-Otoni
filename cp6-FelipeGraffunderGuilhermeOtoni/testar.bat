@echo off
setlocal
cd /d "%~dp0"
call compilar.bat
if errorlevel 1 exit /b 1
set "JAVA=java"
if defined JAVA_HOME set "JAVA=%JAVA_HOME%\bin\java.exe"
"%JAVA%" -cp build ParserTest
if errorlevel 1 exit /b 1
"%JAVA%" -cp build AstTest
if errorlevel 1 exit /b 1
"%JAVA%" -cp build SymbolTableTest
if errorlevel 1 exit /b 1
"%JAVA%" -cp build IdentificacaoTest
if errorlevel 1 exit /b 1
"%JAVA%" -cp build TiposTest
exit /b %errorlevel%
