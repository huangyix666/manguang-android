param([string]$Sdk = "D:\android sdk", [string]$Assets = "web")
$ErrorActionPreference = "Stop"
function Invoke-BuildTool($Tool) {
    & $Tool @args
    if ($LASTEXITCODE -ne 0) { throw "$Tool failed ($LASTEXITCODE)" }
}
Push-Location $PSScriptRoot
try {
    if (!(Test-Path "$Assets/index.html")) { throw "Missing $Assets/index.html" }
    $tools = "$Sdk\build-tools\36.0.0"
    $platform = "$Sdk\platforms\android-36\android.jar"
    $obj = "$PSScriptRoot/build/obj-$([guid]::NewGuid().ToString('N'))"
    New-Item -ItemType Directory -Force "$obj/classes" | Out-Null
    Invoke-BuildTool "$tools/aapt2.exe" compile --dir android/res -o "$obj/res.zip"
    Invoke-BuildTool "$tools/aapt2.exe" link -o "$obj/app.apk" -I $platform --manifest android/AndroidManifest.xml -A $Assets "$obj/res.zip"
    $sources = (Get-ChildItem android -Filter *.java).FullName
    Invoke-BuildTool javac -encoding UTF-8 --release 8 -classpath "$platform;lib/jsoup-1.17.2.jar" -d "$obj/classes" @sources
    $classes = (Get-ChildItem "$obj/classes" -Recurse -Filter *.class).FullName
    Invoke-BuildTool java -cp "$tools/lib/d8.jar" com.android.tools.r8.D8 --min-api 26 --lib $platform --output $obj lib/jsoup-1.17.2.jar @classes
    Invoke-BuildTool jar uf "$obj/app.apk" -C $obj classes.dex
    Invoke-BuildTool "$tools/zipalign.exe" -f 4 "$obj/app.apk" "$obj/aligned.apk"
    if (!(Test-Path android/debug.keystore)) {
        Invoke-BuildTool keytool -genkeypair -keystore android/debug.keystore -alias androiddebugkey -storepass android -keypass android -keyalg RSA -keysize 2048 -validity 10000 -dname "CN=Android Debug,O=Android,C=US"
    }
    Invoke-BuildTool java -jar "$tools/lib/apksigner.jar" sign --ks android/debug.keystore --ks-pass pass:android --out "$obj/signed.apk" "$obj/aligned.apk"
    Invoke-BuildTool java -jar "$tools/lib/apksigner.jar" verify --verbose "$obj/signed.apk"
    Invoke-BuildTool "$tools/zipalign.exe" -c 4 "$obj/signed.apk"
    Copy-Item "$obj/signed.apk" build/Manguang.apk -Force
    Get-Item build/Manguang.apk
} finally {
    Pop-Location
}

