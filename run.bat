@echo off
setlocal
pushd "%~dp0" || exit /b 1
if not exist build mkdir build
set "jdk="
for %%F in (javac.exe) do set "jdk=%%~dp$PATH:F"
if defined JAVA_HOME set "jdk=%JAVA_HOME%\bin\"
(for %%F in (src\main\java\*.java) do @echo src/main/java/%%~nxF) > build\sources.txt
"%jdk%javac.exe" --release 21 -encoding UTF-8 -d build @build/sources.txt
if not errorlevel 1 "%jdk%java.exe" -Dstdout.encoding=UTF-8 -Dstderr.encoding=UTF-8 -cp build Main %*
set "status=%ERRORLEVEL%"
popd
exit /b %status%
