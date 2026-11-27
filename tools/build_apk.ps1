param(
    [switch]$Store   # store channel: disable in-app self-update, let the store update it
)

$ErrorActionPreference = 'Continue'
$proj = 'D:\.dswork\App\ChinGlish'
$sdk = "$env:LOCALAPPDATA\Android\Sdk"
$jdk = 'C:\Program Files\Java\jdk-21.0.11'
$python = 'D:\Python 3.14.6\python.exe'
$androidJar = "$sdk\platforms\android-37.0\android.jar"
$bt = "$sdk\build-tools\36.0.0"
$aapt2 = "$bt\aapt2.exe"
$d8 = "$bt\d8.bat"
$zipalign = "$bt\zipalign.exe"
$apksigner = "$bt\apksigner.bat"
$keytool = "$jdk\bin\keytool.exe"
$app = "$proj\app"
$build = "$proj\build"
$gen = "$build\gen"
$classes = "$build\classes"
$dex = "$build\dex"
$dist = "$proj\dist"
$apkRaw = "$build\app-raw.apk"
$apkDex = "$build\app-with-dex.apk"
$apkAligned = "$build\app-aligned.apk"
# 版本号从 AndroidManifest.xml 读，避免脚本里的文件名和实际版本脱节
$manifestXml = [System.IO.File]::ReadAllText("$app\AndroidManifest.xml")
$versionName = [regex]::Match($manifestXml, 'android:versionName="([^"]+)"').Groups[1].Value
if ([string]::IsNullOrWhiteSpace($versionName)) { throw "无法从 AndroidManifest.xml 读取 versionName" }
$apkFinal = if ($Store) { "$dist\chinglish-$versionName-store.apk" } else { "$dist\chinglish-$versionName.apk" }
$keystore = "$proj\tools\ciwen.keystore"

$env:JAVA_HOME = $jdk
$env:PATH = "$jdk\bin;$env:PATH"

"=== checking inputs ==="
if (-not (Test-Path $androidJar)) { throw "android.jar not found: $androidJar" }
if (-not (Test-Path "$app\assets\dict.db")) { throw "dict.db missing; run: py tools\build_dict.py" }
if (-not (Test-Path "$app\AndroidManifest.xml")) { throw "manifest missing" }

"=== cleaning ==="
Remove-Item $build -Recurse -Force -ErrorAction SilentlyContinue
New-Item -ItemType Directory -Force -Path $gen, $classes, $dex, $dist | Out-Null

# 渠道开关：生成 BuildFlags，决定是否保留应用内自更新
$genSrc = "$build\gen-src\com\ciwen\app"
New-Item -ItemType Directory -Force -Path $genSrc | Out-Null
$selfUpdate = if ($Store) { 'false' } else { 'true' }
$flags = @"
package com.ciwen.app;

/** 构建时生成，请勿手改。false = 商店渠道，由应用商店负责更新。 */
final class BuildFlags {
    private BuildFlags() {}
    static final boolean SELF_UPDATE = $selfUpdate;
}
"@
[System.IO.File]::WriteAllText("$genSrc\BuildFlags.java", $flags, [System.Text.UTF8Encoding]::new($false))
"channel: " + $(if ($Store) { "store（关闭应用内自更新）" } else { "github（保留应用内自更新）" })

"=== aapt2 compile ==="
& $aapt2 compile --dir "$app\res" -o "$build\res.zip"
if ($LASTEXITCODE -ne 0) { throw "aapt2 compile failed ($LASTEXITCODE)" }

"=== aapt2 link ==="
& $aapt2 link -o $apkRaw -I $androidJar --manifest "$app\AndroidManifest.xml" --java $gen -A "$app\assets" "$build\res.zip"
if ($LASTEXITCODE -ne 0) { throw "aapt2 link failed ($LASTEXITCODE)" }

"=== javac ==="
$javaFiles = @(Get-ChildItem "$app\src" -Recurse -Filter *.java | ForEach-Object { $_.FullName })
$javaFiles += @(Get-ChildItem $gen -Recurse -Filter *.java | ForEach-Object { $_.FullName })
$javaFiles += @(Get-ChildItem "$build\gen-src" -Recurse -Filter *.java | ForEach-Object { $_.FullName })
& "$jdk\bin\javac.exe" --release 8 -encoding UTF-8 -classpath $androidJar -d $classes $javaFiles
if ($LASTEXITCODE -ne 0) { throw "javac failed ($LASTEXITCODE)" }

"=== d8 ==="
$classFiles = @(Get-ChildItem $classes -Recurse -Filter *.class | ForEach-Object { $_.FullName })
if ($classFiles.Count -eq 0) { throw "no class files produced" }
$d8Args = "$build\d8-args.txt"
Set-Content -Path $d8Args -Value $classFiles -Encoding ASCII
& $d8 --release --min-api 26 --lib $androidJar --output $dex "@$d8Args"
if ($LASTEXITCODE -ne 0) { throw "d8 failed ($LASTEXITCODE)" }
if (-not (Test-Path "$dex\classes.dex")) { throw "d8 did not produce classes.dex" }

"=== package + align ==="
& $python "$proj\tools\add_dex.py" $apkRaw "$dex\classes.dex" $apkDex
if ($LASTEXITCODE -ne 0) { throw "add_dex failed ($LASTEXITCODE)" }
& $zipalign -f 4 $apkDex $apkAligned
if ($LASTEXITCODE -ne 0) { throw "zipalign failed ($LASTEXITCODE)" }

"=== keystore ==="
if (-not (Test-Path $keystore)) {
    & $keytool -genkeypair -v -keystore $keystore -alias ciwen -keyalg RSA -keysize 2048 `
        -validity 10000 -storepass "ciwen2026" -keypass "ciwen2026" `
        -dname "CN=Ciwen, O=Personal, C=CN" 2>&1 | Select-Object -Last 3
    if ($LASTEXITCODE -ne 0) { throw "keytool failed ($LASTEXITCODE)" }
}

"=== sign ==="
& $apksigner sign --ks $keystore --ks-key-alias ciwen `
    --ks-pass "pass:ciwen2026" --key-pass "pass:ciwen2026" `
    --out $apkFinal $apkAligned
if ($LASTEXITCODE -ne 0) { throw "apksigner sign failed ($LASTEXITCODE)" }

"=== verify ==="
& $apksigner verify --verbose $apkFinal
if ($LASTEXITCODE -ne 0) { throw "apksigner verify failed ($LASTEXITCODE)" }
& $aapt2 dump badging $apkFinal | Select-Object -First 6

$size = (Get-Item $apkFinal).Length
"=== DONE ==="
"APK: $apkFinal"
"Size: {0:N1} MB" -f ($size / 1MB)
exit 0
