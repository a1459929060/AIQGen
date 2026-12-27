"""健康检查接口。"""
from common.api import Api


def test_health():
    resp = Api().get("/health")
    assert resp.status_code == 200
    assert resp.json().get("code") == 0
