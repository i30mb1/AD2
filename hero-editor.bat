@echo off
rem Panel for editing hero guides and descriptions. Double-click to start, close the window to stop.
chcp 65001 >nul
cd /d "%~dp0"
title AD2 hero editor
call "%~dp0gradlew.bat" :core:parser:installDist -q --console=plain
if errorlevel 1 (
  pause
  exit /b 1
)
set "JAVA=java"
if defined JAVA_HOME set "JAVA=%JAVA_HOME%\bin\java"
"%JAVA%" -Dstdout.encoding=UTF-8 -cp "core\parser\build\install\parser\lib\*" n7.ad2.parser.editor.EditorServerKt --tunnel --open
pause
