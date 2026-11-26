$ErrorActionPreference = 'Continue'
$sdk = "$env:LOCALAPPDATA\Android\Sdk"
$proj = 'C:\Users\sss15\Documents\deepseek-harness\default-workspace\ciwen-app'
$toolsDir = Join-Path $proj 'tools'
$zip = Join-Path $env:TEMP 'commandlinetools-win.zip'
$extract = Join-Path $env:TEMP 'cmdline-tools-extract'

$env:JAVA_HOME = 'C:\Program Files\Java\jdk-21.0.11'
$env:ANDROID_HOME = $sdk
$env:ANDROID_SDK_ROOT = $sdk
$env:PATH = "$env:JAVA_HOME\bin;$sdk\cmdline-tools\latest\bin;$env:PATH"

"=== [1/6] download commandline-tools ==="
if (-not (Test-Path $zip) -or (Get-Item $zip).Length -lt 100MB) {
  curl.exe -L --retry 3 --silent --show-error -o $zip 'https://dl.google.com/android/repository/commandlinetools-win-13114758_latest.zip'
}
if (-not (Test-Path $zip)) { throw 'commandline-tools download failed' }
"zip size: $((Get-Item $zip).Length)"

"=== [2/6] extract ==="
if (Test-Path $extract) { Remove-Item $extract -Recurse -Force }
Expand-Archive -Path $zip -DestinationPath $extract -Force
New-Item -ItemType Directory -Force -Path "$sdk\cmdline-tools" | Out-Null
if (Test-Path "$sdk\cmdline-tools\latest") { Remove-Item "$sdk\cmdline-tools\latest" -Recurse -Force }
Copy-Item (Join-Path $extract 'cmdline-tools') "$sdk\cmdline-tools\latest" -Recurse -Force
$sdkManager = "$sdk\cmdline-tools\latest\bin\sdkmanager.bat"
$avdManager = "$sdk\cmdline-tools\latest\bin\avdmanager.bat"
"=== [3/6] sdkmanager version ==="
& $sdkManager --version

"=== [4/6] licenses + list ==="
$yes = ("y`r`n" * 40)
$yes | & $sdkManager --licenses 2>&1 | Select-Object -Last 6
& $sdkManager --list 2>&1 | Out-File -Encoding utf8 (Join-Path $toolsDir 'sdkmanager_list.txt')

$imgCandidates = @(
  'system-images;android-36;default;x86_64',
  'system-images;android-35;default;x86_64',
  'system-images;android-36;google_apis;x86_64',
  'system-images;android-35;google_apis;x86_64',
  'system-images;android-34;default;x86_64',
  'system-images;android-34;google_apis;x86_64'
)
$listText = Get-Content (Join-Path $toolsDir 'sdkmanager_list.txt') -Raw
$img = $null
foreach ($c in $imgCandidates) {
  if ($listText -match [regex]::Escape($c)) { $img = $c; break }
}
if (-not $img) { "NO IMAGE FOUND IN LIST"; exit 1 }
"using image: $img"

"=== [5/6] install system image (large download) ==="
& $sdkManager --install $img 2>&1 | Select-Object -Last 8

"=== [6/6] create AVD ==="
$avdName = 'ciwen_test'
$avdDir = "$env:USERPROFILE\.android\avd\$avdName.avd"
if (Test-Path $avdDir) { Remove-Item $avdDir -Recurse -Force }
if (Test-Path "$env:USERPROFILE\.android\avd\$avdName.ini") { Remove-Item "$env:USERPROFILE\.android\avd\$avdName.ini" -Force }
$no = "no`r`n"
$no | & $avdManager create avd -n $avdName -k $img -d pixel_6 --force 2>&1

"=== DONE ==="
Get-ChildItem "$sdk\system-images" -Recurse -Depth 3 -ErrorAction SilentlyContinue | Select-Object -ExpandProperty FullName | Select-Object -First 20
