# Roomly

会议室预约系统（Meeting room booking system）——前后端分离：

- `backend/` — Java 21 + Spring Boot 3 + Spring Data JPA + Flyway + MySQL 8.4，Maven 构建
- `frontend/` — Vue 3 + Ant Design Vue 4 + Vite + Pinia + Vue Router（JavaScript）
- `docs/` — 架构决策记录（`docs/adr/`）与给 agent 的仓库约定（`docs/agents/`）
- `GLOSSARY.md` — 项目领域术语表

## 本地开发环境

| 工具 | 路径 / 版本 |
|---|---|
| JDK 21 | `D:\application\JavaTool\jdk-21`（Temurin 21.0.13.1；全局 `JAVA_HOME` 仍是 JDK 8，构建 Roomly 时需显式指向这里） |
| Maven | `D:\application\JavaTool\apache-maven-3.9.6` |
| MySQL 8.4.9 | `D:\application\mysql`，监听 `127.0.0.1:3306`；启动脚本 `D:\application\mysql\start-mysql.cmd`；库 `roomly`，账号密码见 `D:\application\mysql\CREDENTIALS.txt` |
| GitHub CLI | `D:\application\JavaTool\gh\bin\gh.exe` |

```powershell
# 启动本地 MySQL（开机后执行一次）
D:\application\mysql\start-mysql.cmd

# 后端构建（显式使用 JDK 21）
$env:JAVA_HOME = "D:\application\JavaTool\jdk-21"
D:\application\JavaTool\apache-maven-3.9.6\bin\mvn.cmd -f backend/pom.xml test
```

## 项目状态

骨架搭建中（M0）。配置先于脚手架落地：issue tracker、triage 标签与领域文档布局见 `AGENTS.md` 与 `docs/agents/`。
