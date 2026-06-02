# 开发日志说明

目录：`dev-logs/`

## 1. 目的

用于按天记录开发进度，确保可回溯、可交接、可复盘。

## 2. 命名规则

- 每天一个文件：`YYYY-MM-DD.md`
- 示例：`2026-05-28.md`

## 3. 记录模板

```md
# 开发日志 - YYYY-MM-DD

## 今日完成
- [x] ...

## 今日问题与处理
- 问题：...
- 处理：...

## 明日待办
- [ ] ...

## 风险与备注
- ...
```

## 4. 自动记录方式

可使用项目脚本：`scripts/update-dev-log.ps1`

示例：

```powershell
powershell -ExecutionPolicy Bypass -File .\scripts\update-dev-log.ps1 -Done "完成接口参数校验" -Todo "接入ASR Provider"
```

脚本会自动：

1. 检查并创建 `dev-logs/YYYY-MM-DD.md`
2. 将新完成项追加到“今日完成”
3. 将新待办项追加到“明日待办”

