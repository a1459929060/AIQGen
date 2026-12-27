"""测试配置：接口地址、数据库连接、浏览器通道。

优先级：环境变量 > 本机开发默认值（后端 8080 / 前端 5173 / MySQL ::1:3306）。
数据库密码未通过环境变量设置时，自动读取 aiqgen-backend/secrets-local.yml（已被 git 忽略）。
"""
import os
import re
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]  # 仓库根目录

API_BASE = os.getenv("AIQGEN_API_BASE", "http://127.0.0.1:8080/api")
WEB_BASE = os.getenv("AIQGEN_WEB_BASE", "http://127.0.0.1:5173")

DB_HOST = os.getenv("AIQGEN_DB_HOST", "::1")
DB_PORT = int(os.getenv("AIQGEN_DB_PORT", "3306"))
DB_USER = os.getenv("AIQGEN_DB_USER", "root")
DB_NAME = os.getenv("AIQGEN_DB_NAME", "aiqgen")

# Playwright 使用的浏览器通道：默认用系统已安装的 Edge，避免再下载 Chromium
BROWSER_CHANNEL = os.getenv("AIQGEN_BROWSER_CHANNEL", "msedge")


def _read_backend_secret() -> str:
    secret_file = ROOT / "aiqgen-backend" / "secrets-local.yml"
    if not secret_file.exists():
        return ""
    text = secret_file.read_text(encoding="utf-8")
    match = re.search(r"password:\s*(\S+)", text)
    return match.group(1) if match else ""


DB_PASSWORD = os.getenv("AIQGEN_DB_PASSWORD") or _read_backend_secret()
