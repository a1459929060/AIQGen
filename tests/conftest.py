"""pytest 公共配置：命令行选项、LLM 用例跳过、测试数据清理、后端可用性检查。"""
import pytest
import requests

from common import registry
from common.config import API_BASE
from common.db import cleanup_team


def pytest_addoption(parser):
    parser.addoption(
        "--run-llm",
        action="store_true",
        default=False,
        help="运行需要真实大模型调用的测试（默认跳过）",
    )
    parser.addoption(
        "--keep-data",
        action="store_true",
        default=False,
        help="保留测试数据（默认在会话结束时清理测试创建的空间）",
    )


def pytest_configure(config):
    config.addinivalue_line("markers", "llm: 需要真实大模型调用的测试（默认跳过，加 --run-llm 运行）")
    config.addinivalue_line("markers", "e2e: 前端端到端测试（需要前端 5173 与后端 8080 都在运行）")


def pytest_collection_modifyitems(config, items):
    if config.getoption("--run-llm"):
        return
    skip_marker = pytest.mark.skip(reason="默认跳过真实大模型调用测试；加 --run-llm 运行")
    for item in items:
        if "llm" in item.keywords:
            item.add_marker(skip_marker)


@pytest.fixture(scope="session", autouse=True)
def backend_available():
    """后端不可用时给出明确提示（避免一屏连接错误）。"""
    try:
        resp = requests.get(API_BASE + "/health", timeout=5)
        assert resp.status_code == 200
    except Exception as exc:  # pragma: no cover
        pytest.exit(
            f"后端接口不可用（{API_BASE}/health）：{exc}\n"
            "请先启动后端：cd aiqgen-backend && mvn spring-boot:run",
            returncode=1,
        )
    yield


@pytest.fixture(scope="session", autouse=True)
def cleanup_test_data(request, backend_available):
    """会话结束后清理测试创建的空间数据（--keep-data 可保留用于排查）。"""
    yield
    if request.config.getoption("--keep-data"):
        return
    for team_id in list(registry.TEAM_IDS):
        try:
            cleanup_team(team_id)
        except Exception as exc:  # pragma: no cover
            print(f"[cleanup] 清理测试空间 {team_id} 失败: {exc}")
