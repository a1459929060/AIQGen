# AIQGen 自动化测试工程（Python）

技术栈：**Python 3.12 + pytest + requests**（后端接口/流程测试）+ **Playwright（Python）**（前端 E2E，驱动系统 Edge）。

## 目录结构

```text
tests/
├─ common/              公共层
│  ├─ config.py         接口地址 / 数据库连接 / 浏览器通道（环境变量优先）
│  ├─ api.py            Api 客户端（JWT 头 + 统一响应断言）+ as_int()
│  ├─ flows.py          业务流辅助：注册个人/建团队/邀教师审核/登录
│  ├─ db.py             数据库种子（题目/生成记录/调用日志）与测试空间清理
│  └─ registry.py       登记测试创建的 team_id（会话结束统一清理）
├─ backend/             后端接口测试（pytest + requests）
│  ├─ test_auth.py          P1 注册/登录/团队邀请码/审核/越权/未登录
│  ├─ test_subject.py       P2 学科树（11 科）/知识点/跨学科生成拦截
│  ├─ test_question_flow.py P4 题库范围/审核通过驳回/驳回重提/权限/引用保护
│  ├─ test_paper_flow.py    P5 手动/自动组卷/排序改分/发布/导出/权限
│  ├─ test_stats_logs.py    P6 教师/管理统计/调用日志/配额/权限
│  ├─ test_llm_config.py    P3/P6 模型配置掩码/权限
│  ├─ test_generate_llm.py  P3 真实生成（mark llm，默认跳过）
│  └─ test_health.py        健康检查
├─ e2e/                 前端 E2E（Playwright + 系统 Edge）
│  └─ test_ui.py            登录菜单统计页 / 物理知识点可选 / 试卷导出下载
├─ conftest.py          全局：--run-llm / --keep-data、数据清理、后端可用性检查
├─ pytest.ini           pytest 与 marker 配置
└─ requirements.txt     Python 依赖
```

## 环境准备

前置条件：MySQL（MySQL80）已启动，后端（`http://127.0.0.1:8080`）与前端（`http://127.0.0.1:5173`）都在运行。

```powershell
cd D:\DSH\AIQGen\tests
python -m venv .venv
.\.venv\Scripts\python.exe -m pip install -r requirements.txt
```

> E2E 使用**系统已安装的 Edge**（`channel="msedge"`）作为浏览器，**无需**执行 `playwright install` 下载 Chromium。
> 若机器没有 Edge：安装 Chrome 后设置 `AIQGEN_BROWSER_CHANNEL=chrome`，或执行 `python -m playwright install chromium` 并删除该环境变量（改走内置 Chromium）。

## 运行

```powershell
cd D:\DSH\AIQGen\tests

# 后端接口测试（约 10 秒，不调用真实大模型）
.\.venv\Scripts\python.exe -m pytest backend -v

# 前端 E2E（需前后端都在运行；使用系统 Edge 无头模式）
.\.venv\Scripts\python.exe -m pytest e2e -v

# 真实大模型测试（默认跳过；会消耗 LLM 配额）
.\.venv\Scripts\python.exe -m pytest backend -v -m llm --run-llm

# 全部 + HTML 报告
.\.venv\Scripts\python.exe -m pytest backend e2e -v --html=reports/report.html --self-contained-html

# 排查时保留测试数据（默认会自动清理）
.\.venv\Scripts\python.exe -m pytest backend --keep-data
```

## 配置（环境变量，均可选）

| 变量 | 默认值 | 说明 |
| --- | --- | --- |
| `AIQGEN_API_BASE` | `http://127.0.0.1:8080/api` | 后端接口根地址 |
| `AIQGEN_WEB_BASE` | `http://127.0.0.1:5173` | 前端地址（E2E 用） |
| `AIQGEN_DB_HOST` / `PORT` / `USER` / `NAME` | `::1` / `3306` / `root` / `aiqgen` | 数据库连接 |
| `AIQGEN_DB_PASSWORD` | 读取 `aiqgen-backend/secrets-local.yml` | 数据库密码（不提交仓库） |
| `AIQGEN_BROWSER_CHANNEL` | `msedge` | Playwright 浏览器通道 |

## 设计要点

- **数据自包含 + 自动清理**：每个用例用「时间 + 序号 + 随机」生成唯一用户名并创建独立空间；会话结束后统一删除这些空间的全部测试数据（`registry.py` 登记 team_id，`db.cleanup_team` 清理），不会污染开发数据。
- **确定性**：题目 / 生成记录 / 调用日志等测试数据直接通过 MySQL 种子（`db.py`），不依赖真实大模型，速度快、结果稳定；真实大模型调用单独标记 `llm`，默认跳过。
- **接口约定**：后端 Long / long 全局序列化为字符串（约束规范 §2.5），分页 `total`、ID、统计中的 token/时长均为字符串，断言用 `as_int()` 或与 `str(id)` 比较。
- **断言分层**：
  - 正确性：业务码 0 + 关键字段（状态、计数、总分、答案）；
  - 权限：403 / 404 / 401；
  - 隔离：跨空间访问返回 404、列表数据按 team 隔离；
  - 文件：导出 docx 以 `PK` 开头、pdf 以 `%PDF` 开头，且 `Content-Disposition` 为附件。

> 说明：后端工程内仍保留一个 Java JUnit 单元测试 `JsonRobustParserTest`（解析器内部容错、8 例），随 `mvn test` 运行；它测的是 Java 内部解析逻辑，与 Python 接口/E2E 测试互补。如要求后端测试**全部**为 Python，可删除该文件（`aiqgen-backend/src/test/...`）。
