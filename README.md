# AIQGen — AI 大模型智能辅助试题生成系统

毕业设计项目。系统采用 B/S 架构与前后端分离：后端 Spring Boot 3 + MyBatis-Plus + MySQL，前端 Vue 3 + Vite + Element Plus，通过 HTTP 对接 DeepSeek 大模型 API 完成试题生成，支持**个人使用 / 团队使用**双模式（多租户隔离），Web 端完成后扩展微信小程序端（uni-app）。

## 技术栈

| 层 | 技术 |
| --- | --- |
| 后端 | Spring Boot 3.2.5 / JDK 17 / MyBatis-Plus 3.5.7 / MySQL 8 / Spring Security + JWT / SpringDoc |
| 前端 | Vue 3.4 / TypeScript / Vite 5 / Element Plus / Pinia / Vue Router / Axios |
| 大模型 | DeepSeek（OpenAI 兼容 `/chat/completions` 协议，可配置切换） |
| 小程序（后续） | uni-app（Vue3） |

## 目录结构

```text
AIQGen/
├─ aiqgen-backend/     # 后端工程（Spring Boot）
├─ aiqgen-frontend/    # Web 前端工程（Vue3 + Vite）
├─ sql/                # 数据库脚本（init.sql：15 张表 + 初始数据）
├─ tests/              # 自动化测试工程（Python + pytest + Playwright，见 tests/README.md）
├─ docs/               # 设计文档与开发约束（见 docs/README.md）
└─ README.md
```

## 快速开始

### 1. 数据库

1. 启动 MySQL 8（`net start MySQL80`）
2. 执行建库脚本：

```bash
mysql -uroot -p < sql/init.sql
```

3. 后端数据库密码放在 `aiqgen-backend/secrets-local.yml`（已加入 `.gitignore`，**不要提交**）：

```yaml
spring:
  datasource:
    password: 你的密码
```

### 2. 后端

```bash
cd aiqgen-backend
mvn spring-boot:run
# 健康检查:  http://127.0.0.1:8080/api/health
# 接口文档:  http://127.0.0.1:8080/swagger-ui.html
```

> 数据库连接支持环境变量覆盖：`DB_HOST`（默认 `[::1]`）、`DB_PORT`、`DB_NAME`、`DB_USERNAME`、`DB_PASSWORD`。

### 3. 前端

```bash
cd aiqgen-frontend
npm install
npm run dev
# 访问: http://127.0.0.1:5173/
```

### 3.5 一键启动（Windows 批处理，推荐）

直接双击仓库根目录的 **`启动项目.bat`**：

1. 检查 `java / mvn / node / npm / curl` 是否可用
2. 检查 MySQL（3306）；未运行则自动尝试启动 `MySQL80` 服务（必要时弹窗请求管理员授权）
3. 分别在新窗口启动后端（`mvn spring-boot:run`，8080）与前端（`npm run dev`，5173；首次缺少 `node_modules` 会自动 `npm install`）
4. 等待后端健康检查与前端就绪后，自动打开 `http://127.0.0.1:5173/`

- 停止：关闭「AIQGen 后端」「AIQGen 前端」两个窗口
- 可选参数：`启动项目.bat nobrowser`（不自动打开浏览器）、`启动项目.bat nopause`（结束不暂停）
- 数据库密码仍从 `aiqgen-backend/secrets-local.yml` 读取（也可用环境变量 `DB_PASSWORD`）

### 4. Docker 一键部署（测试环境）

```bash
cp .env.example .env   # 可选，按需修改端口/密码
docker compose up -d --build
# 页面入口: http://localhost/   后端: http://localhost:18080/api/health
```

详见 [docs/07-部署文档.md](docs/07-部署文档.md)。

## 开发文档

| 文档 | 说明 |
| --- | --- |
| [docs/01-技术栈方案.md](docs/01-技术栈方案.md) | 架构、选型、大模型接入方案、部署 |
| [docs/02-功能模块设计.md](docs/02-功能模块设计.md) | 双模式角色权限、13 个模块、接口清单、提示词模板 |
| [docs/03-开发计划.md](docs/03-开发计划.md) | 里程碑与阶段任务 |
| [docs/04-开发环境检查报告.md](docs/04-开发环境检查报告.md) | 本地环境检查与待办 |
| [docs/05-前后端开发约束规范.md](docs/05-前后端开发约束规范.md) | **前后端对齐唯一约束源**（接口/错误码/枚举/数据库/前端规范） |
| [docs/06-数据库设计文档.md](docs/06-数据库设计文档.md) | 15 张表字段、关系、索引、状态机 |

## 开发进度

> 详细进度、下一步计划与跨会话交接信息见 **[开发进度.md](开发进度.md)**（每完成一项任务即更新）。

- [x] P0 前后端骨架 + 联调（`/api/health`）
- [x] 数据库建表（`sql/init.sql`）
- [x] P1 认证与用户管理（注册三入口 / JWT / 团队邀请码）
- [x] P2 学科分类体系（平台公共 + 空间私有）
- [x] P3 LLM 接入与 AI 生成闭环（DeepSeek 联调通过）
- [x] P4 题库管理与审核流
- [x] P5 变式出题 / 智能组卷 / 试卷导出
- [x] P6 统计看板 / 调用日志 / 配额配置
- [x] P7 测试与部署（Python pytest/Playwright 测试工程 + Docker Compose 一键部署，验证通过）
- [ ] P8 微信小程序端
