@echo off

rem --long always gives MAJOR.MINOR[.PATCH]-COMMITS-gHASH: 0.1-47-g1234abc for the 47th commit after the annotated
rem 0.1 tag, 0.1-0-g1234abc on the tagged commit itself, and 0.3.1-5-g1234abc for the 5th after a 0.3.1 tag.
SET "TAG="
FOR /F "tokens=* USEBACKQ" %%g IN (`git describe --long 2^>nul`) do (SET "TAG=%%g")

rem Without a release tag, the fields keep their 1.0.0.1 placeholder: an empty TAG would write an invalid VERSIONINFO.
echo %TAG%| findstr /R "^[0-9][0-9]*\.[0-9][0-9]*-[0-9][0-9]*-g ^[0-9][0-9]*\.[0-9][0-9]*\.[0-9][0-9]*-[0-9][0-9]*-g" >nul || (
  echo No release tag found, keeping the placeholder version fields.
  exit /b 0
)

FOR /F "tokens=1-4 delims=.-" %%a IN ("%TAG%") do (
  SET "MAJOR=%%a"
  SET "MINOR=%%b"
  SET "THIRD=%%c"
  SET "FOURTH=%%d"
)

rem Without a patch, the fourth part is the hash (g1234abc) and the third the commits.
SET "PATCH=0"
SET "COMMITS=%THIRD%"
IF NOT "%FOURTH:~0,1%"=="g" (
  SET "PATCH=%THIRD%"
  SET "COMMITS=%FOURTH%"
)

echo Setting the version fields to %MAJOR%.%MINOR%.%PATCH%.%COMMITS% from %TAG%.
powershell -Command "(gc ..\duckstation-qt\duckstation-qt.rc) -replace '1,0,0,1', '%MAJOR%,%MINOR%,%PATCH%,%COMMITS%' | Out-File -encoding ASCII ..\duckstation-qt\duckstation-qt.rc"
powershell -Command "(gc ..\duckstation-qt\duckstation-qt.rc) -replace '1\.0\.0\.1', '%MAJOR%.%MINOR%.%PATCH%.%COMMITS%' | Out-File -encoding ASCII ..\duckstation-qt\duckstation-qt.rc"
