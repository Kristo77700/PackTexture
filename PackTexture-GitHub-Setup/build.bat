@echo off
where gradle >nul 2>nul
if errorlevel 1 (
  echo Gradle est introuvable. Installe Gradle 9.x et Java 25, puis relance ce fichier.
  pause
  exit /b 1
)
gradle clean build
if errorlevel 1 (
  echo La compilation a echoue. Copie le message d'erreur pour obtenir de l'aide.
) else (
  echo Compilation terminee : build\libs\PackTexture-1.0.0.jar
)
pause
