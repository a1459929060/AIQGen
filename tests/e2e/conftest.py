"""前端 E2E 公共配置：使用系统已安装的 Edge 作为浏览器通道（Playwright 驱动）。

说明：不下载 Playwright 自带 Chromium，通过 browser_type_launch_args 指定 channel=msedge
（可用环境变量 AIQGEN_BROWSER_CHANNEL 改成 chrome 等）。
"""
import pytest
import requests

from common.config import BROWSER_CHANNEL, WEB_BASE


@pytest.fixture(scope="session")
def browser_type_launch_args(browser_type_launch_args):
    """在 pytest-playwright 默认启动参数基础上追加 channel（系统 Edge）。"""
    return {**browser_type_launch_args, "channel": BROWSER_CHANNEL}


@pytest.fixture(scope="session", autouse=True)
def web_available():
    try:
        resp = requests.get(WEB_BASE, timeout=5)
        assert resp.status_code == 200
    except Exception as exc:
        pytest.exit(
            f"前端不可用（{WEB_BASE}）：{exc}\n请先启动前端：cd aiqgen-frontend && npm run dev",
            returncode=1,
        )
    yield


@pytest.fixture
def ui_login(page):
    """返回一个函数：通过页面表单登录（参数为 flows.* 返回的 env）。"""

    def _login(env):
        page.goto(WEB_BASE + "/login")
        page.get_by_placeholder("请输入用户名").fill(env["username"])
        page.get_by_placeholder("请输入密码").fill(env["password"])
        page.get_by_role("button", name="登 录").click()
        page.wait_for_function("() => !location.pathname.startsWith('/login')", timeout=15000)

    return _login
