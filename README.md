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
# 1. 启动本地 MySQL（开机后执行一次）
D:\application\mysql\start-mysql.cmd

# 2. 数据库凭据（仅本机，勿提交）：D:\application\mysql\CREDENTIALS.txt 里的 app password
$env:ROOMLY_DB_PASSWORD = "<app password>"

# 3. 后端（JDK 21，项目自带 settings.xml 指向 D:/repository 与 Maven Central）
$env:JAVA_HOME = "D:\application\JavaTool\jdk-21"
D:\application\JavaTool\apache-maven-3.9.6\bin\mvn.cmd -s backend/settings.xml -f backend/pom.xml spring-boot:run
# 健康检查: GET http://127.0.0.1:8080/api/health

# 4. 前端（Node 22）
cd frontend
npm install
npm run dev        # http://localhost:5173 ，/api 代理到 127.0.0.1:8080
npm run test:unit -- --run
```

数据库结构由 Flyway 管理（`backend/src/main/resources/db/migration/`），应用启动时自动迁移。

## 项目状态

M0 骨架已就绪：

- `backend/` — Spring Boot 3.5.16 + Java 21 + Data JPA + Flyway + MySQL 8.4，`/api/health` 可用，2 个测试通过
- `frontend/` — Vite + Vue 3 + Ant Design Vue 4 + Vue Router + Pinia，首页展示后端健康状态，1 个 Vitest 用例通过
- CI：`.github/workflows/ci.yml`（后端 `mvn test`、前端 Vitest + build）
- 下一步：M1 需求已通过对齐（6 个页面：概览、预订、会议室详情、我的预约、会议室管理、统计）；术语见 `GLOSSARY.md`，关键决策见 `docs/adr/`；待 `/to-spec` 与 `/to-tickets` 拆单后进入实现
