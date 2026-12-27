"""极简接口客户端：封装 Base URL、JWT 头与统一响应断言。"""
from __future__ import annotations

import requests

from .config import API_BASE


class Api:
    """封装一个带（可选）JWT 的 HTTP 客户端。"""

    def __init__(self, token: str | None = None):
        self.token = token
        self.session = requests.Session()
        self.session.headers.update({"Content-Type": "application/json"})

    def _headers(self) -> dict:
        return {"Authorization": f"Bearer {self.token}"} if self.token else {}

    def request(self, method: str, path: str, timeout: int = 60, **kwargs):
        return self.session.request(
            method, API_BASE + path, headers=self._headers(), timeout=timeout, **kwargs
        )

    def get(self, path: str, timeout: int = 60, **params):
        return self.request("GET", path, params=params or None, timeout=timeout)

    def post(self, path: str, json=None, timeout: int = 60):
        return self.request("POST", path, json=json, timeout=timeout)

    def put(self, path: str, json=None):
        return self.request("PUT", path, json=json)

    def delete(self, path: str):
        return self.request("DELETE", path)


def assert_ok(resp) -> object:
    """断言接口成功（HTTP 200 且业务码 0），返回 data。"""
    body = resp.json()
    assert resp.status_code == 200, f"HTTP {resp.status_code}: {body}"
    assert body.get("code") == 0, f"code={body.get('code')} message={body.get('message')}"
    return body.get("data")


def as_int(value) -> int:
    """数值转 int。

    注意：项目约定 Long/long 全局序列化为字符串（见约束规范 §2.5），
    分页 total、统计时长/token 等字段在 JSON 中是字符串，断言前需转换。
    """
    return int(value)
