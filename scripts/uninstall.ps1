# Учебное описание ZerdeAI (RU).
# Удаление установки и ярлыков с отдельной обработкой пользовательских данных.
# Пояснения добавлены в копию исходников; исполняемые выражения сохранены.
$ErrorActionPreference = 'Stop'
Add-Type -AssemblyName System.Windows.Forms
Add-Type -AssemblyName System.Drawing
$installDir = Split-Path -Parent (Split-Path -Parent $MyInvocation.MyCommand.Path)
$registryPath = 'HKCU:\Software\Microsoft\Windows\CurrentVersion\Uninstall\ZerdeAI'
$menuDir = Join-Path ([Environment]::GetFolderPath('StartMenu')) 'Programs\ZerdeAI'
$desktopLink = Join-Path ([Environment]::GetFolderPath('Desktop')) 'Zerde AI.lnk'
$dataDir = Join-Path $env:USERPROFILE 'EduTestSuite2'

# Only remove the registered dedicated application directory. A copied script
# must never turn its parent directory into an arbitrary recursive-delete target.
$installDir = [IO.Path]::GetFullPath($installDir).TrimEnd('\')
$dataFull = [IO.Path]::GetFullPath($dataDir).TrimEnd('\')
$registration = Get-ItemProperty -LiteralPath $registryPath -Name InstallLocation -ErrorAction Stop
if (-not $registration.InstallLocation -or -not $installDir.Equals([IO.Path]::GetFullPath($registration.InstallLocation).TrimEnd('\'),[StringComparison]::OrdinalIgnoreCase)) {
  throw 'Папка не совпадает с зарегистрированной установкой ZerdeAI. Ничего не удалено.'
}
if ($installDir.Length -le 3 -or $installDir -notmatch '^[A-Za-z]:\\') { throw 'Небезопасный путь программы. Ничего не удалено.' }
foreach ($protected in @($dataFull,$env:WINDIR)) {
  $protectedFull = [IO.Path]::GetFullPath($protected).TrimEnd('\')
  if ($installDir.Equals($protectedFull,[StringComparison]::OrdinalIgnoreCase) -or
      $installDir.StartsWith($protectedFull + '\',[StringComparison]::OrdinalIgnoreCase) -or
      $protectedFull.StartsWith($installDir + '\',[StringComparison]::OrdinalIgnoreCase)) {
    throw 'Папка программы пересекается с данными или Windows. Ничего не удалено.'
  }
}
foreach ($protected in @($env:USERPROFILE,$env:LOCALAPPDATA,$env:APPDATA,$env:ProgramFiles,${env:ProgramFiles(x86)},$env:ProgramData,[Environment]::GetFolderPath('DesktopDirectory'),[Environment]::GetFolderPath('MyDocuments'))) {
  if ($protected -and $installDir.Equals([IO.Path]::GetFullPath($protected).TrimEnd('\'),[StringComparison]::OrdinalIgnoreCase)) { throw 'Общую папку нельзя удалить как программу. Ничего не удалено.' }
}
foreach ($marker in @('EduTestSuite.jar','Launch_ZerdeAI.vbs','START_WINDOWS.bat')) {
  if (-not (Test-Path -LiteralPath (Join-Path $installDir $marker) -PathType Leaf)) { throw 'Каталог не распознан как установка ZerdeAI. Ничего не удалено.' }
}
$ancestor = $installDir
while ($ancestor) {
  if (Test-Path -LiteralPath $ancestor) {
    if (((Get-Item -LiteralPath $ancestor -Force).Attributes -band [IO.FileAttributes]::ReparsePoint) -ne 0) { throw 'Ссылки и junction не поддерживаются при удалении. Ничего не удалено.' }
  }
  $parent = [IO.Directory]::GetParent($ancestor)
  $ancestor = if ($null -eq $parent) { $null } else { $parent.FullName }
}

function Assert-NoLinkedChildren([string]$path) {
  if (-not (Test-Path -LiteralPath $path)) { return }
  $pending = New-Object 'System.Collections.Generic.Queue[string]'
  $pending.Enqueue($path)
  while ($pending.Count -gt 0) {
    $current = Get-Item -LiteralPath ($pending.Dequeue()) -Force
    if (($current.Attributes -band [IO.FileAttributes]::ReparsePoint) -ne 0) { throw 'Папка содержит ссылку или junction. Ничего не удалено.' }
    if ($current.PSIsContainer) {
      foreach ($child in @(Get-ChildItem -LiteralPath $current.FullName -Force)) {
        if (($child.Attributes -band [IO.FileAttributes]::ReparsePoint) -ne 0) { throw 'Папка содержит ссылку или junction. Ничего не удалено.' }
        if ($child.PSIsContainer) { $pending.Enqueue($child.FullName) }
      }
    }
  }
}

function Confirm-Remove {
  $form = New-Object Windows.Forms.Form
  $form.Text = 'Удаление Zerde AI';$form.Size = New-Object Drawing.Size(500,240);$form.StartPosition='CenterScreen';$form.FormBorderStyle='FixedDialog';$form.MaximizeBox=$false
  $message = New-Object Windows.Forms.Label
  $message.Text='Будет удалена программа. Учётные записи, задания, попытки и настройки сохранятся.';$message.Location=New-Object Drawing.Point(20,20);$message.Size=New-Object Drawing.Size(440,50)
  $form.Controls.Add($message)
  $full = New-Object Windows.Forms.CheckBox
  $full.Text='Также полностью удалить мои данные и настройки';$full.Checked=$false;$full.Location=New-Object Drawing.Point(20,85);$full.Size=New-Object Drawing.Size(430,28)
  $form.Controls.Add($full)
  $path = New-Object Windows.Forms.Label
  $path.Text=$dataDir;$path.Location=New-Object Drawing.Point(20,115);$path.Size=New-Object Drawing.Size(440,22);$path.AutoEllipsis=$true
  $form.Controls.Add($path)
  $yes = New-Object Windows.Forms.Button;$yes.Text='Удалить программу';$yes.Location=New-Object Drawing.Point(210,155);$yes.Size=New-Object Drawing.Size(145,35)
  $no = New-Object Windows.Forms.Button;$no.Text='Отмена';$no.Location=New-Object Drawing.Point(365,155);$no.Size=New-Object Drawing.Size(95,35)
  $form.Controls.AddRange(@($yes,$no))
  $script:removeData=$false
  $yes.Add_Click({if($full.Checked){$answer=[Windows.Forms.MessageBox]::Show('Удалить без возможности восстановления папку с базой и настройками?','Полное удаление',[Windows.Forms.MessageBoxButtons]::YesNo,[Windows.Forms.MessageBoxIcon]::Warning);if($answer -ne [Windows.Forms.DialogResult]::Yes){return};$script:removeData=$true};$form.DialogResult=[Windows.Forms.DialogResult]::Yes;$form.Close()})
  $no.Add_Click({$form.DialogResult=[Windows.Forms.DialogResult]::Cancel;$form.Close()})
  return ($form.ShowDialog() -eq [Windows.Forms.DialogResult]::Yes)
}

if (-not (Confirm-Remove)) { exit 0 }
Assert-NoLinkedChildren $installDir
foreach ($proc in @(Get-CimInstance Win32_Process -Filter "Name = 'java.exe' OR Name = 'javaw.exe'" -ErrorAction Stop)) {
  if ([string]::IsNullOrWhiteSpace($proc.CommandLine)) { throw 'Не удалось проверить Java-процессы. Закройте ZerdeAI вручную и повторите. Ничего не удалено.' }
  if (($proc.ExecutablePath -and $proc.ExecutablePath.StartsWith($installDir + '\',[StringComparison]::OrdinalIgnoreCase)) -or
      $proc.CommandLine -match '(?i)EduTestSuite(?:\.next)?\.jar|(?:^|\s)(?:SafeLaunch|ZerdeDesktop25|ZerdeMain|DesktopWindow)(?:\s|$)') {
    [Windows.Forms.MessageBox]::Show('Сначала закройте Zerde AI и повторите удаление.','Zerde AI') | Out-Null
    exit 1
  }
}
if ($script:removeData) {
  $expected = [IO.Path]::GetFullPath((Join-Path $env:USERPROFILE 'EduTestSuite2'))
  $actual = [IO.Path]::GetFullPath($dataDir)
  if (-not [string]::Equals($expected,$actual,[StringComparison]::OrdinalIgnoreCase) -or $actual -eq [IO.Path]::GetPathRoot($actual)) { throw 'Путь данных не прошёл проверку. Ничего не удалено.' }
  Assert-NoLinkedChildren $dataDir
}
Remove-Item -LiteralPath $registryPath -Recurse -Force -ErrorAction SilentlyContinue
Remove-Item -LiteralPath $menuDir -Recurse -Force -ErrorAction SilentlyContinue
Remove-Item -LiteralPath $desktopLink -Force -ErrorAction SilentlyContinue
if ($script:removeData -and (Test-Path -LiteralPath $dataDir)) { Remove-Item -LiteralPath $dataDir -Recurse -Force }
if (Test-Path -LiteralPath $installDir) { Remove-Item -LiteralPath $installDir -Recurse -Force }
[Windows.Forms.MessageBox]::Show('Zerde AI удалена.','Удаление завершено') | Out-Null
