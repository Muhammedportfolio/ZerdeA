# Учебное описание ZerdeAI (RU).
# Пересобирает проект и последовательно запускает 11 тестовых Java-программ.
# Пояснения добавлены в копию исходников; исполняемые выражения сохранены.
$ErrorActionPreference = 'Stop'
$root = Split-Path -Parent $PSScriptRoot
Set-Location -LiteralPath $root
& (Join-Path $PSScriptRoot 'build.ps1')
$java = Join-Path $root 'runtime\bin\java.exe'
foreach ($test in @('SuiteTest','HttpTest','PersistenceTest','GoogleLinkTest','TunnelTest','LaunchTest','SupabaseMigrationTest','SecurityTest','AnalyticsTest','LearningTest','OriginAndDocumentTest')) {
  Write-Host "Running $test"
  & $java '-Djava.awt.headless=true' -cp 'EduTestSuite.jar;lib/*' $test
  if ($LASTEXITCODE -ne 0) { throw "Test failed: $test" }
}
Write-Host 'All test programs passed.'
