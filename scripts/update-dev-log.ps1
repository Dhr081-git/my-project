param(
  [string]$Done,
  [string]$Todo
)

$Root = Split-Path -Parent $PSScriptRoot
$LogDir = Join-Path $Root "dev-logs"
if (!(Test-Path $LogDir)) {
  New-Item -ItemType Directory -Path $LogDir | Out-Null
}

$Date = Get-Date -Format "yyyy-MM-dd"
$LogFile = Join-Path $LogDir "$Date.md"

if (!(Test-Path $LogFile)) {
  $init = @"
# 开发日志 - $Date

## 今日完成
- [x] 初始化日志

## 今日问题与处理
- 问题：暂无
- 处理：暂无

## 明日待办
- [ ] 

## 风险与备注
- 
"@
  Set-Content -Path $LogFile -Value $init -Encoding UTF8
}

$content = Get-Content -Path $LogFile -Raw -Encoding UTF8

if ($Done -and $Done.Trim().Length -gt 0) {
  $content = $content -replace "## 今日完成\r?\n", "## 今日完成`r`n- [x] $Done`r`n"
}

if ($Todo -and $Todo.Trim().Length -gt 0) {
  $content = $content -replace "## 明日待办\r?\n", "## 明日待办`r`n- [ ] $Todo`r`n"
}

Set-Content -Path $LogFile -Value $content -Encoding UTF8
Write-Output "开发日志已更新: $LogFile"
