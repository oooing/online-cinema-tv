param(
    [Parameter(Mandatory)][string]$SigningKeyPath,
    [string]$KeyAlias = 'keeper'
)
$ErrorActionPreference = 'Stop'
$sdkRoot = $env:ANDROID_HOME
$javaRoot = $env:JAVA_HOME
if (-not $sdkRoot -or -not $javaRoot) {
    throw 'Set ANDROID_HOME and JAVA_HOME before building.'
}
$buildTools = Join-Path $sdkRoot 'build-tools\36.0.0'
$androidJar = Join-Path $sdkRoot 'platforms\android-36\android.jar'
$out = Join-Path $PSScriptRoot 'build'
$classes = Join-Path $out 'classes'
$dex = Join-Path $out 'dex'
New-Item -ItemType Directory -Force -Path $out,$classes,$dex | Out-Null

function Invoke-Checked([string]$Exe, [string[]]$Arguments) {
    & $Exe @Arguments
    if ($LASTEXITCODE -ne 0) { throw "$Exe failed with exit code $LASTEXITCODE" }
}

$sources = @(Get-ChildItem -LiteralPath (Join-Path $PSScriptRoot 'src') -Recurse -Filter '*.java' -File | Sort-Object FullName | ForEach-Object { $_.FullName })
$classJar = Join-Path $out 'classes.jar'
$unsigned = Join-Path $out 'unsigned.apk'
$aligned = Join-Path $out 'aligned.apk'
$signed = Join-Path $PSScriptRoot 'adb-keeper-android6.apk'
$key = (Resolve-Path -LiteralPath $SigningKeyPath).Path

Invoke-Checked (Join-Path $javaRoot 'bin\javac.exe') (@('-encoding','UTF-8','-source','8','-target','8','-bootclasspath',$androidJar,'-d',$classes) + $sources)
Invoke-Checked (Join-Path $javaRoot 'bin\jar.exe') @('cf',$classJar,'-C',$classes,'.')
Invoke-Checked (Join-Path $buildTools 'd8.bat') @('--release','--lib',$androidJar,'--min-api','23','--output',$dex,$classJar)
Invoke-Checked (Join-Path $buildTools 'aapt2.exe') @('link','-o',$unsigned,'-I',$androidJar,'--manifest',(Join-Path $PSScriptRoot 'AndroidManifest.xml'))
Invoke-Checked (Join-Path $javaRoot 'bin\jar.exe') @('uf',$unsigned,'-C',$dex,'classes.dex')
Invoke-Checked (Join-Path $buildTools 'zipalign.exe') @('-f','4',$unsigned,$aligned)
Invoke-Checked (Join-Path $buildTools 'apksigner.bat') @('sign','--ks',$key,'--ks-key-alias',$KeyAlias,'--v1-signing-enabled','true','--v2-signing-enabled','true','--out',$signed,$aligned)
Invoke-Checked (Join-Path $buildTools 'apksigner.bat') @('verify','--verbose','--print-certs',$signed)
Invoke-Checked (Join-Path $buildTools 'aapt.exe') @('dump','badging',$signed)
Get-FileHash -LiteralPath $signed -Algorithm SHA256
