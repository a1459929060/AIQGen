"""业务级测试辅助：注册/建团/加教师/登录等高频流程。"""
from __future__ import annotations

import itertools
import random
import time

import requests

from . import registry
from .api import Api, assert_ok
from .config import API_BASE

_counter = itertools.count(1)


def suffix() -> str:
    """生成短随机后缀：时间(5位) + 进程内序号(3位) + 随机数(2位)，避免同秒内重名。"""
    return f"{int(time.time()) % 100000:05d}{next(_counter) % 1000:03d}{random.randint(10, 99)}"


def _register(payload: dict):
    return requests.post(API_BASE + "/auth/register", json=payload, timeout=60)


def _login_session(username: str, password: str) -> dict:
    data = assert_ok(requests.post(API_BASE + "/auth/login", json={"username": username, "password": password}, timeout=60))
    return {
        "api": Api(data["token"]),
        "token": data["token"],
        "user": data["user"],
        "team": data["team"],
        "username": username,
        "password": password,
    }


def register_personal(prefix: str = "atp", password: str = "Test1234") -> dict:
    """注册个人空间用户，返回含 api/user/team 的字典。"""
    username = f"{prefix}{suffix()}"
    resp = _register(
        {
            "registerType": "personal",
            "username": username,
            "password": password,
            "realName": "自动化测试",
        }
    )
    data = assert_ok(resp)
    registry.track_team(data["user"]["teamId"])
    return {
        "api": Api(data["token"]),
        "token": data["token"],
        "user": data["user"],
        "team": data["team"],
        "username": username,
        "password": password,
    }


def create_team(prefix: str = "att", password: str = "Admin1234") -> dict:
    """创建团队空间（管理员），返回含 api/user/team 的字典。"""
    username = f"{prefix}{suffix()}"
    resp = _register(
        {
            "registerType": "create-team",
            "teamName": f"自动化测试团队{suffix()}",
            "username": username,
            "password": password,
            "realName": "团队管理员",
        }
    )
    data = assert_ok(resp)
    registry.track_team(data["user"]["teamId"])
    return {
        "api": Api(data["token"]),
        "token": data["token"],
        "user": data["user"],
        "team": data["team"],
        "username": username,
        "password": password,
    }


def add_teacher(admin_api: Api, invite_code: str, prefix: str = "att1", password: str = "Teach1234") -> dict:
    """用邀请码注册教师 → 管理员审核通过 → 登录，返回教师会话字典。"""
    username = f"{prefix}{suffix()}"
    assert_ok(
        _register(
            {
                "registerType": "join-team",
                "inviteCode": invite_code,
                "username": username,
                "password": password,
                "realName": "团队教师",
            }
        )
    )
    pending = assert_ok(admin_api.get("/admin/users", status="pending", page=1, size=50))
    target = next((u for u in pending["list"] if u["username"] == username), None)
    assert target is not None, f"待审核列表未找到教师 {username}"
    assert_ok(admin_api.put(f"/admin/users/{target['id']}/status", {"status": "active"}))
    return _login_session(username, password)


def login(username: str, password: str) -> dict:
    """登录并返回会话字典。"""
    return _login_session(username, password)


def me(api: Api) -> dict:
    """获取当前用户与空间信息（/auth/me）。"""
    return assert_ok(api.get("/auth/me"))
