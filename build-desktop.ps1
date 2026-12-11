# Builds the double-click Windows app "Bible Study" and installs it for the current user.
#
#   .\build-desktop.ps1
#
# What it does:
#   1. builds the app (.\mvnw.cmd package, which also runs the tests)
#   2. packages it with its own copy of Java using jpackage (part of the JDK) into target\desktop\Bible Study
#   3. installs that folder to %LOCALAPPDATA%\Programs\Bible Study (replacing an older version)
#   4. copies the Bible data from .\data to %LOCALAPPDATA%\Bible Study\data the first time, so the app
#      works offline right away (otherwise it would download it on its first start)
#   5. adds "Bible Study" shortcuts to the Desktop and the Start menu
#
# Run it again after changing the code to update the installed app. Quit the app first (tray icon > Quit).
# The app and its data are for your own use only: the CCAT agreement does not allow sharing them.

$ErrorActionPreference = 'Stop'
Set-Location $PSScriptRoot

$name = 'Bible Study'
$installDir = Join-Path $env:LOCALAPPDATA "Programs\$name"
$dataHome = Join-Path $env:LOCALAPPDATA $name

if (Get-Process -Name $name -ErrorAction SilentlyContinue) {
    throw "$name is running. Quit it first (right-click its icon by the clock, then Quit $name)."
}

# ---- find jpackage (it comes with the JDK)
$jpackage = Get-Command jpackage -ErrorAction SilentlyContinue | Select-Object -ExpandProperty Source
if (-not $jpackage -and $env:JAVA_HOME) {
    $candidate = Join-Path $env:JAVA_HOME 'bin\jpackage.exe'
    if (Test-Path $candidate) { $jpackage = $candidate }
}
if (-not $jpackage) {
    $java = Get-Command java -ErrorAction SilentlyContinue | Select-Object -ExpandProperty Source
    if ($java) {
        $candidate = Join-Path (Split-Path $java) 'jpackage.exe'
        if (Test-Path $candidate) { $jpackage = $candidate }
    }
}
if (-not $jpackage) {
    # The "java" on the PATH is often a stand-in (Oracle's installer puts one in Common Files\Oracle\Java\javapath,
    # with no jpackage beside it). Java itself knows where it is installed: ask it for java.home.
    $props = cmd /c "java -XshowSettings:properties -version 2>&1"
    $line = $props | Where-Object { $_ -match '^\s*java\.home = (.+)$' } | Select-Object -First 1
    if ($line -and $line -match '^\s*java\.home = (.+)$') {
        $candidate = Join-Path $Matches[1].Trim() 'bin\jpackage.exe'
        if (Test-Path $candidate) { $jpackage = $candidate }
    }
}
if (-not $jpackage) {
    # The usual install folders of the common JDKs (Oracle, Eclipse Adoptium, Microsoft, Azul Zulu, Amazon Corretto)
    $jpackage = Get-ChildItem 'C:\Program Files\Java\jdk*\bin\jpackage.exe',
            'C:\Program Files\Eclipse Adoptium\jdk-*\bin\jpackage.exe',
            'C:\Program Files\Microsoft\jdk-*\bin\jpackage.exe',
            'C:\Program Files\Zulu\zulu-*\bin\jpackage.exe',
            'C:\Program Files\Amazon Corretto\jdk*\bin\jpackage.exe' -ErrorAction SilentlyContinue |
        Sort-Object FullName -Descending | Select-Object -First 1 -ExpandProperty FullName
}
if (-not $jpackage) {
    throw ('jpackage was not found. It comes with the JDK (version 14 or later). If a JDK is installed, point ' +
        'JAVA_HOME at its folder, e.g. $env:JAVA_HOME = ''C:\Program Files\Java\jdk-27'', and run this again.')
}
Write-Host "Using $jpackage"

# ---- 1. build
Write-Host 'Building...'
& .\mvnw.cmd -B -q package
if ($LASTEXITCODE -ne 0) { throw 'The Maven build failed.' }
$jar = Get-ChildItem target\bible-study-app-*.jar | Where-Object { $_.Name -notlike '*.original' } | Select-Object -First 1
if (-not $jar) { throw 'The built jar was not found in target.' }

# ---- 2. package
$staging = 'target\desktop-input'
$output = 'target\desktop'
Remove-Item $staging, $output -Recurse -Force -ErrorAction SilentlyContinue
New-Item -ItemType Directory -Force $staging | Out-Null
Copy-Item $jar.FullName (Join-Path $staging 'bible-study.jar')
Write-Host 'Packaging with its own Java (takes a minute)...'
& $jpackage --type app-image --name $name --input $staging --main-jar bible-study.jar `
    --dest $output --icon packaging\icon.ico --app-version 1.0.0 `
    --description 'Interlinear Bible: Hebrew, Greek and LXX with Strong''s numbers' `
    --java-options '-Dfile.encoding=UTF-8'
if ($LASTEXITCODE -ne 0) { throw 'jpackage failed.' }

# ---- 3. install
Write-Host "Installing to $installDir"
if (Test-Path $installDir) { Remove-Item $installDir -Recurse -Force }
New-Item -ItemType Directory -Force (Split-Path $installDir) | Out-Null
Copy-Item (Join-Path $output $name) $installDir -Recurse

# ---- 4. data
$targetData = Join-Path $dataHome 'data'
if (-not (Test-Path (Join-Path $targetData 'raw')) -and (Test-Path 'data\raw')) {
    Write-Host "Copying the Bible data to $targetData (about 400 MB)..."
    New-Item -ItemType Directory -Force $targetData | Out-Null
    Copy-Item 'data\raw' $targetData -Recurse
    if (Test-Path 'data\bible.db') { Copy-Item 'data\bible.db' $targetData }
}

# ---- 5. shortcuts
$exe = Join-Path $installDir "$name.exe"
$shell = New-Object -ComObject WScript.Shell
$places = @(
    [Environment]::GetFolderPath('Desktop'),
    (Join-Path ([Environment]::GetFolderPath('StartMenu')) 'Programs')
)
foreach ($place in $places) {
    $link = $shell.CreateShortcut((Join-Path $place "$name.lnk"))
    $link.TargetPath = $exe
    $link.WorkingDirectory = $installDir
    $link.IconLocation = "$exe,0"
    $link.Description = 'Interlinear Bible'
    $link.Save()
}

Write-Host ''
Write-Host "Done. Double-click '$name' on your Desktop (or find it in the Start menu)."
