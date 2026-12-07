#requires -Version 5.1
# Учебное описание ZerdeAI (RU).
# Готовит резервную копию остановленной локальной установки перед обновлением. Не заменяет online-backup PostgreSQL.
# Пояснения добавлены в копию исходников; исполняемые выражения сохранены.
<#
Offline local-folder backup for Windows PowerShell 5.1.
Close ZerdeAI and every server using these data before running this script.
Do not start them until this script finishes. No process is ever terminated.
PostgreSQL/cloud data is NOT backed up by this script.

This script was statically reviewed in the delivery environment. PowerShell
was unavailable there; execution on Windows has not been verified.
#>
[CmdletBinding()]
param(
    [string]$DataDirectory = (Join-Path $env:USERPROFILE 'EduTestSuite2'),
    [string]$BackupRoot = (Join-Path $env:USERPROFILE 'ZerdeAI_Backups'),
    [ValidateSet('H2', 'PostgreSQL')]
    [string]$DatabaseMode = 'H2'
)

Set-StrictMode -Version Latest
$ErrorActionPreference = 'Stop'
if ($env:OS -ne 'Windows_NT') { throw 'Run this script in Windows PowerShell on the computer that owns the data.' }

function Get-SafeLocalPath([string]$Path) {
    if ([string]::IsNullOrWhiteSpace($Path)) { throw 'A non-empty local path is required.' }
    $full = [IO.Path]::GetFullPath($Path).TrimEnd('\')
    if ($full -notmatch '^[A-Za-z]:\\' -or $full.Length -le 3) {
        throw 'Use an absolute directory path on a local Windows drive, not a drive root or network share.'
    }
    $drive = [IO.DriveInfo]::new([IO.Path]::GetPathRoot($full))
    if ($drive.DriveType -eq [IO.DriveType]::Network) { throw 'Network drives are not supported for this offline backup.' }
    return $full
}

function Assert-NoReparseAncestors([string]$Path) {
    $current = $Path
    while (-not [string]::IsNullOrEmpty($current)) {
        if (Test-Path -LiteralPath $current) {
            $entry = Get-Item -LiteralPath $current -Force
            if (($entry.Attributes -band [IO.FileAttributes]::ReparsePoint) -ne 0) {
                throw 'A symbolic link, junction or redirected directory was found. Use a real local directory.'
            }
        }
        $parent = [IO.Directory]::GetParent($current)
        $current = if ($null -eq $parent) { $null } else { $parent.FullName }
    }
}

function Assert-ZerdeStopped {
    # Inspect without logging command lines, which can contain private values.
    try {
        $javaProcesses = @(Get-CimInstance Win32_Process -Filter "Name = 'java.exe' OR Name = 'javaw.exe'" -ErrorAction Stop)
    } catch {
        throw 'Cannot inspect Java processes. No backup was approved. Check access under the same Windows account as ZerdeAI.'
    }
    foreach ($process in $javaProcesses) {
        if ([string]::IsNullOrWhiteSpace($process.CommandLine)) {
            throw ('Cannot inspect Java process PID ' + $process.ProcessId + '. Verify its owner and close only the relevant ZerdeAI application yourself.')
        }
        if ($process.CommandLine -match '(?i)EduTestSuite(?:\.next)?\.jar|(?:^|\s)(?:SafeLaunch|ZerdeDesktop25|DesktopWindow|Server|AdminConsole)(?:\s|$)') {
            throw ('ZerdeAI or a Java server appears to be running (PID ' + $process.ProcessId + '). Close it normally and retry. No process was stopped.')
        }
    }
}

function Get-Inventory([string]$Base) {
    $pending = [System.Collections.Generic.Queue[string]]::new()
    $pending.Enqueue($Base)
    while ($pending.Count -gt 0) {
        $folder = $pending.Dequeue()
        foreach ($entry in @(Get-ChildItem -LiteralPath $folder -Force -ErrorAction Stop)) {
            if (($entry.Attributes -band [IO.FileAttributes]::ReparsePoint) -ne 0) {
                throw 'The data folder contains a link or junction. Backup stopped without following it.'
            }
            $relative = $entry.FullName.Substring($Base.Length + 1)
            if ($entry.PSIsContainer) {
                [pscustomobject][ordered]@{ Relative = $relative; Kind = 'directory'; Length = 0; LastWriteTicks = $entry.LastWriteTimeUtc.Ticks }
                $pending.Enqueue($entry.FullName)
            } else {
                [pscustomobject][ordered]@{ Relative = $relative; Kind = 'file'; Length = $entry.Length; LastWriteTicks = $entry.LastWriteTimeUtc.Ticks }
            }
        }
    }
}

function Write-NewText([string]$Path, [string]$Text) {
    $stream = [IO.File]::Open($Path, [IO.FileMode]::CreateNew, [IO.FileAccess]::Write, [IO.FileShare]::None)
    try {
        $bytes = ([Text.UTF8Encoding]::new($false)).GetBytes($Text)
        $stream.Write($bytes, 0, $bytes.Length)
        $stream.Flush($true)
    } finally { $stream.Dispose() }
}

$source = Get-SafeLocalPath $DataDirectory
$backupBase = Get-SafeLocalPath $BackupRoot
if (-not (Test-Path -LiteralPath $source -PathType Container)) { throw 'The data directory does not exist. Check the configured edutest.home path.' }
if ($backupBase.Equals($source, [StringComparison]::OrdinalIgnoreCase) -or $backupBase.StartsWith($source + '\', [StringComparison]::OrdinalIgnoreCase)) {
    throw 'The backup destination must be outside the data directory.'
}
Assert-NoReparseAncestors $source
Assert-NoReparseAncestors $backupBase
Assert-ZerdeStopped

if ($DatabaseMode -eq 'H2') {
    if ($env:ZERDEAI_DB_URL -or $env:ZERDEAI_DB_USER -or $env:ZERDEAI_DB_PASSWORD) {
        throw 'PostgreSQL settings were detected. Confirm the actual database mode and use -DatabaseMode PostgreSQL for a local-files-only backup.'
    }
    if (-not (Test-Path -LiteralPath (Join-Path $source 'database.mv.db') -PathType Leaf)) {
        throw 'database.mv.db was not found. Check DataDirectory and DatabaseMode; an empty folder is not a database backup.'
    }
}
Write-Warning 'Keep ZerdeAI, its server, and any tools editing these files closed until this script finishes. This is not an online snapshot.'
Write-Warning 'Only local files are copied. PostgreSQL/cloud records require a separate verified database backup.'

$entries = @(Get-Inventory $source | Sort-Object Relative)
$files = @($entries | Where-Object { $_.Kind -eq 'file' })
if ($files.Count -eq 0) { throw 'The source contains no files to back up.' }
$before = ConvertTo-Json -InputObject $entries -Depth 4 -Compress
$handles = @{}
$destination = $null
$complete = $false

try {
    # Hold exclusive read handles for ALL files throughout the copy. In
    # particular, opening database.mv.db with FileShare.None must fail while
    # the H2 process holds it. Copy from these handles, not a second file open.
    foreach ($entry in $files) {
        try {
            $handles[$entry.Relative] = [IO.File]::Open((Join-Path $source $entry.Relative), [IO.FileMode]::Open, [IO.FileAccess]::Read, [IO.FileShare]::None)
        } catch {
            throw ('Cannot exclusively open ' + $entry.Relative + '. The file may be in use or inaccessible. Close ZerdeAI/server normally and retry; no process was stopped.')
        }
    }
    $lockedInventory = @(Get-Inventory $source | Sort-Object Relative)
    if ((ConvertTo-Json -InputObject $lockedInventory -Depth 4 -Compress) -cne $before) {
        throw 'The source changed while acquiring locks. Stop the application and retry.'
    }
    Assert-ZerdeStopped

    if (-not (Test-Path -LiteralPath $backupBase -PathType Container)) {
        [void][IO.Directory]::CreateDirectory($backupBase)
    }
    Assert-NoReparseAncestors $backupBase
    $name = 'ZerdeAI-offline-' + [DateTime]::UtcNow.ToString('yyyyMMddTHHmmssZ') + '-' + [guid]::NewGuid().ToString('N')
    $destination = Join-Path $backupBase $name
    if (Test-Path -LiteralPath $destination) { throw 'The backup destination already exists. It will not be overwritten.' }
    [void][IO.Directory]::CreateDirectory($destination)
    Assert-NoReparseAncestors $destination

    # A backup includes both settings.enc and local.key. Restrict the new
    # directory before writing any private content; fail if ACLs cannot be set.
    $identity = [Security.Principal.WindowsIdentity]::GetCurrent().User
    $acl = [Security.AccessControl.DirectorySecurity]::new()
    $acl.SetOwner($identity)
    $acl.SetAccessRuleProtection($true, $false)
    $inherit = [Security.AccessControl.InheritanceFlags]::ContainerInherit -bor [Security.AccessControl.InheritanceFlags]::ObjectInherit
    $acl.AddAccessRule([Security.AccessControl.FileSystemAccessRule]::new($identity, [Security.AccessControl.FileSystemRights]::FullControl, $inherit, [Security.AccessControl.PropagationFlags]::None, [Security.AccessControl.AccessControlType]::Allow))
    $systemSid = [Security.Principal.SecurityIdentifier]::new('S-1-5-18')
    $acl.AddAccessRule([Security.AccessControl.FileSystemAccessRule]::new($systemSid, [Security.AccessControl.FileSystemRights]::FullControl, $inherit, [Security.AccessControl.PropagationFlags]::None, [Security.AccessControl.AccessControlType]::Allow))
    Set-Acl -LiteralPath $destination -AclObject $acl -ErrorAction Stop

    $incomplete = Join-Path $destination 'BACKUP_INCOMPLETE.txt'
    Write-NewText $incomplete 'This copy is incomplete until backup-manifest.json reports complete AND this file has been removed. Do not use an incomplete copy for rollback.'
    $payload = Join-Path $destination 'EduTestSuite2'
    [void][IO.Directory]::CreateDirectory($payload)
    foreach ($entry in @($entries | Where-Object { $_.Kind -eq 'directory' })) {
        [void][IO.Directory]::CreateDirectory((Join-Path $payload $entry.Relative))
    }

    $records = [System.Collections.Generic.List[object]]::new()
    [long]$copiedBytes = 0
    foreach ($entry in $files) {
        $read = $handles[$entry.Relative]
        $read.Position = 0
        $target = Join-Path $payload $entry.Relative
        $write = [IO.File]::Open($target, [IO.FileMode]::CreateNew, [IO.FileAccess]::Write, [IO.FileShare]::None)
        try { $read.CopyTo($write, 131072); $write.Flush($true) }
        finally { $write.Dispose() }
        $read.Position = 0
        $sha = [Security.Cryptography.SHA256]::Create()
        try { $sourceHash = ([BitConverter]::ToString($sha.ComputeHash($read))).Replace('-', '').ToLowerInvariant() }
        finally { $sha.Dispose() }
        $targetHash = (Get-FileHash -LiteralPath $target -Algorithm SHA256).Hash.ToLowerInvariant()
        if ($sourceHash -cne $targetHash -or $read.Length -ne $entry.Length) { throw ('Copy verification failed for ' + $entry.Relative) }
        $records.Add([pscustomobject][ordered]@{ path = $entry.Relative; bytes = $read.Length; sha256 = $sourceHash; sourceLastWriteTicksUtc = $entry.LastWriteTicks })
        $copiedBytes += $read.Length
    }

    $after = @(Get-Inventory $source | Sort-Object Relative)
    if ((ConvertTo-Json -InputObject $after -Depth 4 -Compress) -cne $before) {
        throw 'The source changed during backup. The copy remains marked incomplete; stop all writers and retry.'
    }
    Assert-ZerdeStopped
    $manifest = [ordered]@{
        format = 'ZerdeAI-offline-folder-backup-1'
        status = 'complete'
        createdUtc = [DateTime]::UtcNow.ToString('o')
        sourceDirectory = $source
        declaredDatabaseMode = $DatabaseMode
        payloadDirectory = 'EduTestSuite2'
        includesPostgreSQLDatabase = $false
        exclusiveFileHandlesHeldDuringCopy = $true
        fileCount = $files.Count
        bytes = $copiedBytes
        files = @($records.ToArray())
        note = 'Local file content copy only; no online snapshot or database restore validation is claimed. Windows ACLs were restricted for this backup; NTFS alternate streams and original ACLs are not archived.'
    }
    Write-NewText (Join-Path $destination 'backup-manifest.json') (ConvertTo-Json -InputObject $manifest -Depth 6)
    Remove-Item -LiteralPath $incomplete -ErrorAction Stop
    $complete = $true
} finally {
    foreach ($handle in $handles.Values) { $handle.Dispose() }
    if (-not $complete -and $null -ne $destination) {
        Write-Warning ('Backup did not complete. Preserve your original data. Do not use this partial destination for rollback: ' + $destination)
    }
}

Write-Host ('Local offline backup verified by SHA-256: ' + $destination)
Write-Host ('Files: ' + $files.Count + '; bytes: ' + $copiedBytes)
Write-Host 'Keep this directory private. PostgreSQL data and files outside DataDirectory are not included.'
