@echo off
rem Avvia il backend in locale: PostgreSQL embedded + dati demo (vedi LocalOrbitaApplication).
rem Se JAVA_HOME non e' valido, lo ricava dal primo java presente nel PATH.
setlocal
set "BACKEND_DIR=%~dp0"
if not exist "%JAVA_HOME%\bin\java.exe" (
  for /f "delims=" %%j in ('where java') do (
    if not defined FOUND_JAVA (
      set "FOUND_JAVA=1"
      for %%d in ("%%~dpj..") do set "JAVA_HOME=%%~fd"
    )
  )
)
cd /d "%BACKEND_DIR%"
call "%BACKEND_DIR%mvnw.cmd" spring-boot:test-run "-Dspring-boot.run.main-class=it.orbita.LocalOrbitaApplication" %*
