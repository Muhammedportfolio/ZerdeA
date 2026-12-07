# Учебное описание ZerdeAI (RU).
# Установка и обновление ZerdeAI на Windows: подготовка каталога приложения, launcher и ярлыков. Рабочие данные размещаются отдельно от программных файлов.
# Пояснения добавлены в копию исходников; исполняемые выражения сохранены.
$ErrorActionPreference = 'Stop'
Add-Type -AssemblyName System.Windows.Forms
Add-Type -AssemblyName System.Drawing

$script:installDir = Join-Path $env:LOCALAPPDATA 'Programs\ZerdeAI'
$registryPath = 'HKCU:\Software\Microsoft\Windows\CurrentVersion\Uninstall\ZerdeAI'
$menuDir = Join-Path ([Environment]::GetFolderPath('StartMenu')) 'Programs\ZerdeAI'
$payload = Join-Path $PSScriptRoot 'payload.zip'
if (Test-Path -LiteralPath $registryPath) {
  $registeredPath = (Get-ItemProperty -LiteralPath $registryPath -Name InstallLocation -ErrorAction SilentlyContinue).InstallLocation
  if ($registeredPath -and (Test-Path -LiteralPath (Join-Path $registeredPath 'EduTestSuite.jar'))) { $script:installDir = $registeredPath }
}

function Test-Installed {
  return (Test-Path -LiteralPath $registryPath) -and (Test-Path -LiteralPath (Join-Path $script:installDir 'EduTestSuite.jar'))
}
function Test-AppRunning {
  $prefix = [IO.Path]::GetFullPath($script:installDir).TrimEnd('\') + '\'
  try {
    $processes = @(Get-CimInstance Win32_Process -Filter "Name = 'java.exe' OR Name = 'javaw.exe'" -ErrorAction Stop)
  } catch {
    throw 'Не удалось проверить запущенные Java-приложения. Закройте ZerdeAI и повторите установку под тем же пользователем Windows.'
  }
  foreach ($proc in $processes) {
    if ($proc.ExecutablePath -and $proc.ExecutablePath.StartsWith($prefix,[StringComparison]::OrdinalIgnoreCase)) { return $true }
    if ([string]::IsNullOrWhiteSpace($proc.CommandLine)) {
      throw ('Не удалось проверить Java-процесс PID ' + $proc.ProcessId + '. Установщик не завершает процессы. Проверьте и закройте ZerdeAI вручную.')
    }
    if ($proc.CommandLine -match '(?i)EduTestSuite(?:\.next)?\.jar|(?:^|\s)(?:SafeLaunch|ZerdeDesktop25|ZerdeMain|DesktopWindow)(?:\s|$)') { return $true }
  }
  return $false
}
function Assert-NoLinkedChildren([string]$path) {
  if (-not (Test-Path -LiteralPath $path)) { return }
  $pending = New-Object 'System.Collections.Generic.Queue[string]'
  $pending.Enqueue($path)
  while ($pending.Count -gt 0) {
    $current = Get-Item -LiteralPath ($pending.Dequeue()) -Force
    if (($current.Attributes -band [IO.FileAttributes]::ReparsePoint) -ne 0) { throw 'Папка содержит ссылку или junction. Изменение файлов остановлено.' }
    if ($current.PSIsContainer) {
      foreach ($child in @(Get-ChildItem -LiteralPath $current.FullName -Force)) {
        if (($child.Attributes -band [IO.FileAttributes]::ReparsePoint) -ne 0) { throw 'Папка содержит ссылку или junction. Изменение файлов остановлено.' }
        if ($child.PSIsContainer) { $pending.Enqueue($child.FullName) }
      }
    }
  }
}
function Get-SafeInstallDirectory([string]$value) {
  if ([string]::IsNullOrWhiteSpace($value) -or $value -notmatch '^[A-Za-z]:\\') {
    throw 'Выберите отдельную папку программы на локальном диске, например C:\Users\ВашеИмя\AppData\Local\Programs\ZerdeAI.'
  }
  $target = [IO.Path]::GetFullPath($value).TrimEnd('\')
  $driveRoot = [IO.Path]::GetPathRoot($target).TrimEnd('\')
  if ($target.Equals($driveRoot,[StringComparison]::OrdinalIgnoreCase) -or $target.Length -le 3) { throw 'Создайте отдельную папку ZerdeAI; корень диска использовать нельзя.' }
  $drive = New-Object IO.DriveInfo ([IO.Path]::GetPathRoot($target))
  if ($drive.DriveType -eq [IO.DriveType]::Network) { throw 'Выберите папку на локальном диске, а не сетевое подключение.' }
  $data = [IO.Path]::GetFullPath((Join-Path $env:USERPROFILE 'EduTestSuite2')).TrimEnd('\')
  $blocked = @($driveRoot, $env:USERPROFILE, $env:LOCALAPPDATA, $env:APPDATA, $env:ProgramFiles, ${env:ProgramFiles(x86)}, $env:ProgramData,
    [Environment]::GetFolderPath('DesktopDirectory'), [Environment]::GetFolderPath('MyDocuments'), (Join-Path $env:LOCALAPPDATA 'Programs'))
  foreach ($item in $blocked) {
    if ($item -and $target.Equals([IO.Path]::GetFullPath($item).TrimEnd('\'),[StringComparison]::OrdinalIgnoreCase)) {
      throw 'Нельзя устанавливать ZerdeAI в корень диска или общую системную/личную папку. Создайте отдельную папку ZerdeAI.'
    }
  }
  foreach ($protected in @($data, $env:WINDIR, $PSScriptRoot)) {
    $protectedPath = [IO.Path]::GetFullPath($protected).TrimEnd('\')
    if ($target.Equals($protectedPath,[StringComparison]::OrdinalIgnoreCase) -or
        $target.StartsWith($protectedPath + '\',[StringComparison]::OrdinalIgnoreCase) -or
        $protectedPath.StartsWith($target + '\',[StringComparison]::OrdinalIgnoreCase)) {
      throw 'Папка программы не должна пересекаться с пользовательскими данными, Windows или временной папкой установщика.'
    }
  }
  $ancestor = $target
  while ($ancestor) {
    if (Test-Path -LiteralPath $ancestor) {
      $entry = Get-Item -LiteralPath $ancestor -Force
      if (($entry.Attributes -band [IO.FileAttributes]::ReparsePoint) -ne 0) {
        throw 'Выберите обычную папку без символических ссылок и junction.'
      }
    }
    $parent = [IO.Directory]::GetParent($ancestor)
    $ancestor = if ($null -eq $parent) { $null } else { $parent.FullName }
  }
  if (Test-Path -LiteralPath $target) {
    if (-not (Test-Path -LiteralPath $target -PathType Container)) { throw 'Путь установки занят файлом.' }
    $children = @(Get-ChildItem -LiteralPath $target -Force)
    if ($children.Count -gt 0) {
      foreach ($marker in @('EduTestSuite.jar','Launch_ZerdeAI.vbs','START_WINDOWS.bat')) {
        if (-not (Test-Path -LiteralPath (Join-Path $target $marker) -PathType Leaf)) {
          throw 'Выбранная папка уже содержит посторонние файлы. Выберите пустую папку или прежний каталог программы ZerdeAI.'
        }
      }
    }
  }
  Assert-NoLinkedChildren $target
  return $target
}
function Set-Shortcut([string]$path,[string]$target,[string]$shortcutArguments,[string]$icon) {
  $shell = New-Object -ComObject WScript.Shell
  $shortcut = $shell.CreateShortcut($path)
  $shortcut.TargetPath = $target
  $shortcut.Arguments = $shortcutArguments
  $shortcut.WorkingDirectory = $script:installDir
  if ($icon) { $shortcut.IconLocation = $icon }
  $shortcut.Save()
}
function Install-App {
  if (-not (Test-Path -LiteralPath $payload)) { throw 'Не найден payload.zip рядом с установщиком.' }
  $script:installDir = Get-SafeInstallDirectory $script:installDir
  if (Test-AppRunning) { throw 'Сначала закройте ZerdeAI, затем повторите установку или обновление.' }
  $parent = Split-Path -Parent $script:installDir
  New-Item -ItemType Directory -Path $parent -Force | Out-Null
  $temp = Join-Path $env:TEMP ('ZerdeAI-Setup-' + [guid]::NewGuid().ToString('N'))
  try {
    New-Item -ItemType Directory -Path $temp -Force | Out-Null
    Expand-Archive -LiteralPath $payload -DestinationPath $temp -Force
    $source = Join-Path $temp 'ZerdeAI_Project'
    if (-not (Test-Path -LiteralPath (Join-Path $source 'EduTestSuite.jar'))) { throw 'Архив неполный: не найден EduTestSuite.jar.' }
    New-Item -ItemType Directory -Path $script:installDir -Force | Out-Null
    Copy-Item -Path (Join-Path $source '*') -Destination $script:installDir -Recurse -Force
    New-Item -ItemType Directory -Path $menuDir -Force | Out-Null
    $desktop = [Environment]::GetFolderPath('DesktopDirectory', 'Create')
    $launcher = Join-Path $script:installDir 'Launch_ZerdeAI.vbs'
    $wscript = Join-Path $env:WINDIR 'System32\wscript.exe'
    Set-Shortcut (Join-Path $menuDir 'Zerde AI.lnk') $wscript ('"' + $launcher + '"') (Join-Path $script:installDir 'assets\icon.ico')
    Set-Shortcut (Join-Path $desktop 'Zerde AI.lnk') $wscript ('"' + $launcher + '"') (Join-Path $script:installDir 'assets\icon.ico')
    $uninstaller = Join-Path $script:installDir 'scripts\uninstall.ps1'
    $powershell = Join-Path $PSHOME 'powershell.exe'
    $quoted = '"' + $uninstaller + '"'
    New-Item -Path $registryPath -Force | Out-Null
    Set-ItemProperty $registryPath DisplayName 'Zerde AI'
    Set-ItemProperty $registryPath DisplayVersion '2.5.0-review.1'
    Set-ItemProperty $registryPath Publisher 'ZerdeAI'
    Set-ItemProperty $registryPath InstallLocation $script:installDir
    Set-ItemProperty $registryPath UninstallString ('"' + $powershell + '" -NoProfile -ExecutionPolicy Bypass -File ' + $quoted)
    Set-ItemProperty $registryPath NoModify 1 -Type DWord
    Set-ItemProperty $registryPath NoRepair 1 -Type DWord
    Set-Shortcut (Join-Path $menuDir 'Удалить ZerdeAI.lnk') $powershell ('-NoProfile -ExecutionPolicy Bypass -File ' + $quoted) ''
  } finally {
    Remove-Item -LiteralPath $temp -Recurse -Force -ErrorAction SilentlyContinue
  }
}

$form = New-Object Windows.Forms.Form
$form.Text = 'Zerde AI — установка'
$form.Size = New-Object Drawing.Size(560,310)
$form.StartPosition = 'CenterScreen'
$form.FormBorderStyle = 'FixedDialog'
$form.MaximizeBox = $false
$form.Font = New-Object Drawing.Font('Segoe UI',10)
$title = New-Object Windows.Forms.Label
$title.Text = 'ZERDE AI'
$title.Font = New-Object Drawing.Font('Segoe UI',22,[Drawing.FontStyle]::Bold)
$title.Location = New-Object Drawing.Point(28,22);$title.Size = New-Object Drawing.Size(460,42)
$form.Controls.Add($title)
$pathLabel = New-Object Windows.Forms.Label
$pathLabel.Text = 'Папка программы';$pathLabel.Location = New-Object Drawing.Point(30,82);$pathLabel.Size = New-Object Drawing.Size(460,22)
$form.Controls.Add($pathLabel)
$pathBox = New-Object Windows.Forms.TextBox
$pathBox.Text = $script:installDir;$pathBox.Location = New-Object Drawing.Point(30,108);$pathBox.Size = New-Object Drawing.Size(485,28)
$form.Controls.Add($pathBox)
$info = New-Object Windows.Forms.Label
$info.Text = 'Данные аккаунтов, заданий и оценок хранятся отдельно и сохраняются при обновлении.'
$info.Location = New-Object Drawing.Point(30,145);$info.Size = New-Object Drawing.Size(485,42)
$form.Controls.Add($info)
$install = New-Object Windows.Forms.Button
$install.Text = if (Test-Installed) { 'Обновить' } else { 'Установить' }
$install.Location = New-Object Drawing.Point(30,205);$install.Size = New-Object Drawing.Size(115,38)
$form.Controls.Add($install)
$launch = New-Object Windows.Forms.Button
$launch.Text = 'Запустить';$launch.Location = New-Object Drawing.Point(155,205);$launch.Size = New-Object Drawing.Size(105,38)
$launch.Enabled = Test-Installed;$form.Controls.Add($launch)
$remove = New-Object Windows.Forms.Button
$remove.Text = 'Удалить';$remove.Location = New-Object Drawing.Point(270,205);$remove.Size = New-Object Drawing.Size(95,38)
$remove.Enabled = Test-Installed;$form.Controls.Add($remove)
$close = New-Object Windows.Forms.Button
$close.Text = 'Закрыть';$close.Location = New-Object Drawing.Point(410,205);$close.Size = New-Object Drawing.Size(105,38)
$form.Controls.Add($close)
$install.Add_Click({ try { $script:installDir = $pathBox.Text.Trim(); if ([string]::IsNullOrWhiteSpace($script:installDir)) { throw 'Укажите папку установки.' }; Install-App; [Windows.Forms.MessageBox]::Show('Установка завершена. Ярлык «Zerde AI» создан на рабочем столе.','Zerde AI') | Out-Null; $launch.Enabled=$true;$remove.Enabled=$true;$install.Text='Обновить' } catch { [Windows.Forms.MessageBox]::Show($_.Exception.Message,'Zerde AI') | Out-Null } })
$launch.Add_Click({ $launcher = Join-Path $script:installDir 'Launch_ZerdeAI.vbs'; if (Test-Path -LiteralPath $launcher) { Start-Process -FilePath 'wscript.exe' -ArgumentList ('"' + $launcher + '"') -WorkingDirectory $script:installDir } else { [Windows.Forms.MessageBox]::Show('Файл запуска не найден. Выполните обновление программы.','Zerde AI') | Out-Null } })
$remove.Add_Click({ Start-Process -FilePath (Join-Path $PSHOME 'powershell.exe') -ArgumentList ('-NoProfile -ExecutionPolicy Bypass -File "' + (Join-Path $script:installDir 'scripts\uninstall.ps1') + '"') -WorkingDirectory $script:installDir; $form.Close() })
$close.Add_Click({ $form.Close() })
[void]$form.ShowDialog()
