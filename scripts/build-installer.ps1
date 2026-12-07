#requires -Version 5.1
# Учебное описание ZerdeAI (RU).
# Пересобирает JAR, проверяет классы и ресурсы, готовит payload и создаёт Windows EXE с оболочкой SetupBootstrap.
# Пояснения добавлены в копию исходников; исполняемые выражения сохранены.
[CmdletBinding()]
param(
    [string]$OutputDirectory = (Join-Path (Split-Path -Parent $PSScriptRoot) 'outputs'),
    [switch]$PrepareOnly,
    [switch]$UseIExpress
)

Set-StrictMode -Version Latest
$ErrorActionPreference = 'Stop'
if ($env:OS -ne 'Windows_NT') { throw 'Run this script on Windows with Windows PowerShell 5.1 and a full JDK 17.' }
$root = [IO.Path]::GetFullPath((Split-Path -Parent $PSScriptRoot)).TrimEnd('\')
$output = [IO.Path]::GetFullPath($OutputDirectory).TrimEnd('\')
$rootPrefix = $root + '\'
if ($output.Equals($root, [StringComparison]::OrdinalIgnoreCase)) { throw 'Use a separate output directory, not the project root.' }
if ($output.StartsWith($rootPrefix, [StringComparison]::OrdinalIgnoreCase)) {
    $relativeOutput = $output.Substring($rootPrefix.Length)
    if ($relativeOutput -notmatch '^(?i:outputs?|dist)(\\|$)') { throw 'An output inside the project must be under output, outputs, or dist.' }
}

# Only a unique directory created by this invocation is ever cleaned up.
$stage = Join-Path ([IO.Path]::GetTempPath()) ('ZerdeAI-InstallerBuild-' + [guid]::NewGuid().ToString('N'))
$keepStage = $false
$candidate = $null
$stageCreated = $false
$packageRoot = Join-Path $stage 'ZerdeAI_Project'
$payloadZip = Join-Path $stage 'payload.zip'
$outputExe = Join-Path $output 'ZerdeAI_Setup.exe'
$allowedDirectories = @('src','web','assets','lib','windows-lib','runtime','tools','scripts','baseline','licenses','supabase','migrations','docs','verification')
$allowedRootFiles = @(
    '.gitignore','AGENTS.md','README.md','README_RU.md','PROJECT_MAP_RU.md','CHANGELOG_RU.md','PORTFOLIO_RU.md',
    'INSTALL_AND_UPDATE_RU.md','CHANGED_FILES_RU.md','SUPABASE_MIGRATION_RU.md','VERSION.txt','START_HERE.txt',
    'EduTestSuite.jar','Install-ZerdeAI.ps1','START_SUPABASE.ps1','BUILD_PROJECT.cmd','TEST_PROJECT.cmd','BUILD_INSTALLER.cmd',
    'START_WINDOWS.bat','START_SERVER.bat','START_WIFI.bat','START_ZERDE_SAFE.bat','START_SUPABASE.bat','CONNECT.bat',
    'Launch_ZerdeAI.vbs','ЗАПУСТИТЬ_ZERDE_AI.vbs','INSTALLER_BUILD_RU.md','CODEX_BUILD_INSTALLER_PROMPT_RU.md',
    'OPEN_GUIDE_RU.html','SOURCE_MAP_RU.md','SOURCE_ANNOTATION_MANIFEST.json','ANNOTATED_DELIVERY_CHECKS.json','START_HERE_ANNOTATED_RU.txt'
)

function Test-PackagePath([string]$Relative) {
    $normal = $Relative.Replace('\','/')
    $parts = $normal.Split('/')
    foreach ($part in $parts) {
        if ($part -in @('build','output','outputs','dist','work','data','private-ai','node_modules','__pycache__','cache','caches','installer-stage','temurin17','browser-check-classes')) { return $false }
        if ($part -like 'generated-*' -or $part -like 'browser-check-data*') { return $false }
        if ($part.StartsWith('.') -and $part -ne '.gitignore') { return $false }
    }
    $leaf = $parts[-1]
    if ($leaf -eq 'FIRST_LOGIN.txt' -or $leaf -eq 'temurin17-jdk.zip' -or $leaf -like '.env*') { return $false }
    if ($leaf -match '(?i)\.(key|enc|pyc|tmp|temp)$|\.(mv|trace)\.db$|\.next\.(jar|exe)$|\.migration-backup\.json$') { return $false }
    return $true
}

function Add-PackageItem([IO.FileSystemInfo]$Item) {
    $relative = $Item.FullName.Substring($rootPrefix.Length)
    if (-not (Test-PackagePath $relative)) { return }
    if (($Item.Attributes -band [IO.FileAttributes]::ReparsePoint) -ne 0) { throw ('Refusing a link or junction in the package: ' + $relative) }
    $target = Join-Path $packageRoot $relative
    if ($Item.PSIsContainer) {
        [void][IO.Directory]::CreateDirectory($target)
        foreach ($child in @(Get-ChildItem -LiteralPath $Item.FullName -Force)) { Add-PackageItem $child }
    } else {
        [void][IO.Directory]::CreateDirectory([IO.Path]::GetDirectoryName($target))
        [IO.File]::Copy($Item.FullName, $target, $false)
    }
}

function Get-StreamHash([IO.Stream]$Stream) {
    $sha = [Security.Cryptography.SHA256]::Create()
    try { return ([BitConverter]::ToString($sha.ComputeHash($Stream))).Replace('-', '').ToLowerInvariant() }
    finally { $sha.Dispose() }
}

function Assert-CurrentJar {
    $jarPath = Join-Path $root 'EduTestSuite.jar'
    $jar = [IO.Compression.ZipFile]::OpenRead($jarPath)
    try {
        foreach ($required in @('SafeLaunch.class','Server.class','web/index.html','web/app.js','web/analytics.js','web/courses.js','assets/icon.png','assets/fonts/DejaVuSans.ttf')) {
            if ($null -eq $jar.GetEntry($required)) { throw ('The rebuilt JAR is incomplete: ' + $required) }
        }
        foreach ($directory in @('web','assets')) {
            foreach ($file in @(Get-ChildItem -LiteralPath (Join-Path $root $directory) -Recurse -File -Force)) {
                if (($file.Attributes -band [IO.FileAttributes]::ReparsePoint) -ne 0) { throw 'A JAR resource cannot be a reparse point.' }
                $relative = $file.FullName.Substring($rootPrefix.Length).Replace('\','/')
                $entry = $jar.GetEntry($relative)
                if ($null -eq $entry) { throw ('JAR resource is missing: ' + $relative) }
                $stream = $entry.Open()
                try { $embeddedHash = Get-StreamHash $stream } finally { $stream.Dispose() }
                if ($embeddedHash -cne (Get-FileHash -LiteralPath $file.FullName -Algorithm SHA256).Hash.ToLowerInvariant()) {
                    throw ('JAR resource differs from the current source: ' + $relative)
                }
            }
        }
        foreach ($entry in @($jar.Entries | Where-Object { $_.FullName.EndsWith('.class') })) {
            $stream = $entry.Open()
            $reader = New-Object IO.BinaryReader ($stream)
            try {
                $header = $reader.ReadBytes(8)
                if ($header.Length -ne 8 -or $header[0] -ne 0xCA -or $header[1] -ne 0xFE -or $header[2] -ne 0xBA -or $header[3] -ne 0xBE -or $header[6] -ne 0 -or $header[7] -ne 61) {
                    throw ('Unexpected Java class version: ' + $entry.FullName)
                }
            } finally { $reader.Dispose() }
        }
    } finally { $jar.Dispose() }
}

function Assert-PortableExecutable([string]$File) {
    if (-not (Test-Path -LiteralPath $File -PathType Leaf)) { throw 'The installer compiler did not produce a new executable.' }
    $stream = [IO.File]::OpenRead($File)
    $reader = New-Object IO.BinaryReader ($stream)
    try {
        if ($stream.Length -lt 128 -or $reader.ReadUInt16() -ne 0x5A4D) { throw 'The installer output has no valid MZ header.' }
        $stream.Position = 0x3C
        $offset = $reader.ReadUInt32()
        if ($offset -lt 64 -or $offset -gt $stream.Length - 4) { throw 'The installer PE header offset is invalid.' }
        $stream.Position = $offset
        if ($reader.ReadUInt32() -ne 0x00004550) { throw 'The installer output has no valid PE signature.' }
    } finally { $reader.Dispose() }
}

try {
    # Always rebuild: merely finding an older JAR is not proof of current sources.
    Write-Host 'Rebuilding the application from the current Java and web sources...'
    & (Join-Path $PSScriptRoot 'build.ps1')
    Add-Type -AssemblyName System.IO.Compression.FileSystem
    Assert-CurrentJar
    foreach ($required in @('runtime\bin\java.exe','runtime\bin\javaw.exe','windows-lib','lib','src','web','assets\icon.ico','Launch_ZerdeAI.vbs','Install-ZerdeAI.ps1','scripts\uninstall.ps1','VERSION.txt')) {
        if (-not (Test-Path -LiteralPath (Join-Path $root $required))) { throw ('Required application component is missing: ' + $required) }
    }
    New-Item -ItemType Directory -Path $output -Force | Out-Null
    if (Test-Path -LiteralPath $stage) { throw 'The unique build staging path already exists; nothing was removed.' }
    [void][IO.Directory]::CreateDirectory($stage)
    $stageCreated = $true
    [void][IO.Directory]::CreateDirectory($packageRoot)
    foreach ($directory in $allowedDirectories) {
        $path = Join-Path $root $directory
        if (Test-Path -LiteralPath $path -PathType Container) { Add-PackageItem (Get-Item -LiteralPath $path -Force) }
    }
    foreach ($name in $allowedRootFiles) {
        $path = Join-Path $root $name
        if (Test-Path -LiteralPath $path -PathType Leaf) { Add-PackageItem (Get-Item -LiteralPath $path -Force) }
    }
    # Explicit entry names keep ZIP paths portable in Windows PowerShell 5.1,
    # whose .NET Framework ZipFile can otherwise emit backslash separators.
    Add-Type -AssemblyName System.IO.Compression
    $payloadWriter = [IO.Compression.ZipFile]::Open($payloadZip, [IO.Compression.ZipArchiveMode]::Create)
    try {
        foreach ($file in @(Get-ChildItem -LiteralPath $packageRoot -Recurse -File -Force)) {
            $entryName = $file.FullName.Substring($stage.Length + 1).Replace('\', '/')
            [void][IO.Compression.ZipFileExtensions]::CreateEntryFromFile($payloadWriter, $file.FullName, $entryName, [IO.Compression.CompressionLevel]::Optimal)
        }
    } finally { $payloadWriter.Dispose() }
    $payload = [IO.Compression.ZipFile]::OpenRead($payloadZip)
    try {
        foreach ($required in @('EduTestSuite.jar','src/Server.java','web/index.html','web/i18n-legacy.js','runtime/bin/javaw.exe','lib','windows-lib','Launch_ZerdeAI.vbs','Install-ZerdeAI.ps1')) {
            if ($required -in @('lib','windows-lib')) {
                if (-not @($payload.Entries | Where-Object { $_.FullName.StartsWith('ZerdeAI_Project/' + $required + '/') -and $_.FullName.EndsWith('.jar') }).Count) { throw ('The payload has no libraries: ' + $required) }
            } elseif ($null -eq $payload.GetEntry('ZerdeAI_Project/' + $required)) { throw ('The payload is incomplete: ' + $required) }
        }
        foreach ($entry in $payload.Entries) {
            $relative = $entry.FullName.Substring('ZerdeAI_Project/'.Length)
            if (-not (Test-PackagePath $relative)) { throw ('An excluded file entered the payload: ' + $relative) }
        }
    } finally { $payload.Dispose() }
    Copy-Item -LiteralPath (Join-Path $root 'Install-ZerdeAI.ps1') -Destination (Join-Path $stage 'Install-ZerdeAI.ps1')
    if ($PrepareOnly) {
        $keepStage = $true
        Write-Host ('Prepared payload and installer script: ' + $stage)
        Write-Host 'No EXE was built. Keep payload.zip beside Install-ZerdeAI.ps1 when using this prepared directory.'
        return
    }

    $candidates = @(
        (Join-Path $env:WINDIR 'Microsoft.NET\Framework64\v4.0.30319\csc.exe'),
        (Join-Path $env:WINDIR 'Microsoft.NET\Framework\v4.0.30319\csc.exe')
    )
    $csc = @($candidates | Where-Object { Test-Path -LiteralPath $_ -PathType Leaf } | Select-Object -First 1)
    $iexpress = Join-Path $env:WINDIR 'System32\iexpress.exe'
    $candidate = Join-Path $output ('ZerdeAI_Setup.' + [guid]::NewGuid().ToString('N') + '.next.exe')
    if (Test-Path -LiteralPath $candidate) { throw 'The unique executable candidate already exists.' }
    if (-not $UseIExpress -and $csc.Count -gt 0) {
        $cscArgs = @('/nologo','/target:winexe','/platform:anycpu','/optimize+','/codepage:65001',('/out:' + $candidate),('/win32icon:' + (Join-Path $root 'assets\icon.ico')),('/resource:' + (Join-Path $stage 'Install-ZerdeAI.ps1') + ',ZerdeAI_Installer'),('/resource:' + $payloadZip + ',ZerdeAI_Payload'),(Join-Path $PSScriptRoot 'SetupBootstrap.cs'))
        & $csc[0] @cscArgs
        if ($LASTEXITCODE -ne 0) { throw 'C# installer compilation failed. The previous setup file was preserved. Try -UseIExpress only if the error is compiler-specific.' }
    } else {
        if (-not (Test-Path -LiteralPath $iexpress -PathType Leaf)) { throw 'Neither an available .NET Framework C# compiler nor Windows IExpress was found. Use -PrepareOnly to retain payload.zip and its installer script.' }
        if (-not $UseIExpress) { Write-Warning 'C# compiler unavailable; using Windows IExpress for this build.' }
        $sedPath = Join-Path $stage 'ZerdeAI_Setup.sed'
        $sed = @"
[Version]
Class=IEXPRESS
SEDVersion=3
[Options]
PackagePurpose=InstallApp
ShowInstallProgramWindow=1
HideExtractAnimation=1
UseLongFileName=1
InsideCompressed=0
CAB_FixedSize=0
CAB_ResvCodeSigning=0
RebootMode=N
InstallPrompt=%InstallPrompt%
DisplayLicense=%DisplayLicense%
FinishMessage=%FinishMessage%
TargetName=%TargetName%
FriendlyName=%FriendlyName%
AppLaunched=%AppLaunched%
PostInstallCmd=%PostInstallCmd%
AdminQuietInstCmd=
UserQuietInstCmd=
SourceFiles=SourceFiles
[Strings]
InstallPrompt=
DisplayLicense=
FinishMessage=
TargetName=$candidate
FriendlyName=Zerde AI Setup
AppLaunched=powershell.exe -NoLogo -NoProfile -STA -ExecutionPolicy Bypass -File Install-ZerdeAI.ps1
PostInstallCmd=<None>
FILE0="Install-ZerdeAI.ps1"
FILE1="payload.zip"
[SourceFiles]
SourceFiles0=$stage\
[SourceFiles0]
%FILE0%=
%FILE1%=
"@
        # IExpress has a legacy SED reader. Keep this fallback ASCII-only;
        # the ordinary C# route supports Unicode paths without this restriction.
        $sedEncoding = [Text.Encoding]::ASCII
        if ($sedEncoding.GetString($sedEncoding.GetBytes($sed)) -cne $sed) { throw 'The IExpress fallback requires ASCII-only TEMP/output paths. Use the ordinary C# build route for Unicode paths.' }
        [IO.File]::WriteAllText($sedPath, $sed, $sedEncoding)
        $process = Start-Process -FilePath $iexpress -ArgumentList @('/N','/Q','/M',('"' + $sedPath + '"')) -Wait -PassThru -WindowStyle Hidden
        if ($process.ExitCode -ne 0) { throw ('IExpress failed with exit code ' + $process.ExitCode + '. The previous setup file was preserved.') }
    }
    Assert-PortableExecutable $candidate
    Move-Item -LiteralPath $candidate -Destination $outputExe -Force
    $candidate = $null
    $hash = (Get-FileHash -LiteralPath $outputExe -Algorithm SHA256).Hash.ToLowerInvariant()
    [IO.File]::WriteAllText(($outputExe + '.sha256'), ($hash + '  ZerdeAI_Setup.exe' + [Environment]::NewLine), (New-Object Text.UTF8Encoding $false))
    Write-Host ('Setup created: ' + $outputExe)
    Write-Host ('SHA-256: ' + $hash)
    Write-Host 'PE/package verification passed. Installation, upgrade, shortcut and launch still require an actual Windows test.'
} finally {
    if ($null -ne $candidate -and (Test-Path -LiteralPath $candidate)) { Remove-Item -LiteralPath $candidate -Force -ErrorAction SilentlyContinue }
    if ($stageCreated -and -not $keepStage -and (Test-Path -LiteralPath $stage)) { Remove-Item -LiteralPath $stage -Recurse -Force -ErrorAction SilentlyContinue }
}
