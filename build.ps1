# Builds TuneWheel from these sources (Windows, JDK 17, Minecraft 1.20.1 with Forge 47 installed in the launcher).
#
#   powershell -ExecutionPolicy Bypass -File build.ps1 -Mod path\to\tunewheel-1.20.1-0.1.0.jar
#
# -Mod is the released file: pictures, music, videos, the 3D model and the MP3 decoder are taken from it, because they
# are not in this repository. The result is build\tunewheel-1.20.1-0.1.0.jar. Nothing is downloaded: the game's own
# libraries in .minecraft are used.
param(
  [Parameter(Mandatory = $true)][string]$Mod,
  [string]$Minecraft = "$env:APPDATA\.minecraft"
)
$ErrorActionPreference = 'Stop'
$here = Split-Path -Parent $MyInvocation.MyCommand.Path
$jarName = 'tunewheel-1.20.1-0.1.0.jar'
if (-not (Test-Path $Mod -PathType Leaf)) { throw "File not found: $Mod" }
$Mod = (Resolve-Path $Mod).Path

# --- JDK 17
$jdk = @($env:JAVA_HOME) + @(Get-ChildItem "$env:ProgramFiles\Eclipse Adoptium", "$env:ProgramFiles\Java" -Directory -ErrorAction SilentlyContinue | Where-Object { $_.Name -match '17' } | ForEach-Object { $_.FullName }) |
  Where-Object { $_ -and (Test-Path "$_\bin\javac.exe") -and ((Get-Content "$_\release" -ErrorAction SilentlyContinue) -match 'JAVA_VERSION="17') } | Select-Object -First 1
if (-not $jdk) { throw 'JDK 17 not found (set JAVA_HOME).' }

# --- the game's libraries, as the Forge 1.20.1 profile lists them
$lib = "$Minecraft\libraries"
$profileFile = Get-ChildItem "$Minecraft\versions" -Recurse -Filter *.json -ErrorAction SilentlyContinue | Where-Object { $_.Name -match 'Forge.*1\.20\.1|1\.20\.1.*forge' } | Select-Object -First 1
if (-not $profileFile) { throw "Forge 1.20.1 not found in $Minecraft" }
$cp = New-Object System.Collections.Generic.List[string]
# Forge's patched game classes come before the plain ones
Get-ChildItem "$lib\net\minecraftforge\forge" -Recurse -Filter '*.jar' | Where-Object { $_.Name -match '^forge-1\.20\.1-47.*-(client|universal)\.jar$' } | Sort-Object Name | ForEach-Object { $cp.Add($_.FullName) }
foreach ($l in (Get-Content $profileFile.FullName -Raw -Encoding UTF8 | ConvertFrom-Json).libraries) {
  $p = $null
  if ($l.downloads.artifact.path) { $p = $l.downloads.artifact.path }
  elseif ($l.artifact.path) { $p = $l.artifact.path }
  elseif ($l.name) { $q = $l.name -split ':'; $p = ($q[0] -replace '\.', '/') + "/$($q[1])/$($q[2])/$($q[1])-$($q[2])" + $(if ($q.Count -gt 3) { '-' + $q[3] }) + '.jar' }
  if ($p -and (Test-Path "$lib\$p")) { $cp.Add((Resolve-Path "$lib\$p").Path) }
}
Get-ChildItem "$lib\net\minecraft\client" -Recurse -Filter '*1.20.1*srg.jar' | ForEach-Object { $cp.Add($_.FullName) }
Get-ChildItem "$lib\net\minecraftforge" -Recurse -Filter '*.jar' | Where-Object { $_.Name -match '^(fmlloader|fmlcore|javafmllanguage)-1\.20\.1-47|^eventbus-6|^forgespi-|^mergetool.*api' } | ForEach-Object { $cp.Add($_.FullName) }
Get-ChildItem "$lib\org\apache\maven" -Recurse -Filter 'maven-artifact-*.jar' -ErrorAction SilentlyContinue | ForEach-Object { $cp.Add($_.FullName) }
$cp.Add($Mod)  # the MP3 decoder (JLayer)
$cp = $cp | Select-Object -Unique

# --- a short temp path, because Windows PowerShell can't open very long ones
$work = Join-Path ([IO.Path]::GetTempPath()) ('tunewheel-' + [DateTime]::Now.Ticks)
New-Item -ItemType Directory -Force "$work\classes", "$work\mod" | Out-Null
try {
  # --- compile
  $utf8 = New-Object Text.UTF8Encoding $false
  $quote = { param($s) '"' + ($s -replace '\\', '/') + '"' }
  $java = @(Get-ChildItem "$here\src", "$here\stubs" -Recurse -Filter *.java)
  [IO.File]::WriteAllText("$work\cp.txt", '-cp ' + (& $quote ($cp -join ';')), $utf8)
  [IO.File]::WriteAllLines("$work\srcs.txt", [string[]]($java | ForEach-Object { & $quote $_.FullName }), $utf8)
  "Compiling $($java.Count) files..."
  & "$jdk\bin\javac.exe" "-J-Dfile.encoding=UTF-8" "@$work\cp.txt" -encoding UTF-8 --release 17 -g -nowarn -Xlint:none -XDsuppressNotes -d "$work\classes" "@$work\srcs.txt"
  if ($LASTEXITCODE -ne 0) { throw 'Compiling failed, see the errors above.' }

  # --- package: the released file with these classes and resources in place of its own
  Push-Location "$work\mod"
  try { & "$jdk\bin\jar.exe" xf $Mod } finally { Pop-Location }
  if (-not (Test-Path "$work\mod\assets\ipodmod")) { throw "This is not a TuneWheel file: $Mod" }
  Remove-Item "$work\mod\dev" -Recurse -Force
  Copy-Item "$here\resources\*" "$work\mod" -Recurse -Force
  Copy-Item "$work\classes\dev" "$work\mod" -Recurse
  New-Item -ItemType Directory -Force "$here\build" | Out-Null
  & "$jdk\bin\jar.exe" cfm "$work\$jarName" "$here\resources\META-INF\MANIFEST.MF" -C "$work\mod" dev -C "$work\mod" META-INF/mods.toml -C "$work\mod" pack.mcmeta -C "$work\mod" logo.png -C "$work\mod" assets -C "$work\mod" data -C "$work\mod" javazoom
  if ($LASTEXITCODE -ne 0) { throw 'Packaging failed.' }
  Copy-Item "$work\$jarName" "$here\build\$jarName" -Force
  "Done: build\$jarName ({0:N1} MB)" -f ((Get-Item "$here\build\$jarName").Length / 1MB)
} finally { Remove-Item $work -Recurse -Force -ErrorAction SilentlyContinue }
