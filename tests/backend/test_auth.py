"""认证与用户管理（对应 P1）。"""
import requests

from common import flows
from common.api import Api, assert_ok
from common.config import API_BASE


def test_register_personal_login_and_me():
    env = flows.register_personal("ata")
    api = env["api"]

    me = assert_ok(api.get("/auth/me"))
    assert me["user"]["username"] == env["username"]
    assert me["user"]["role"] == "admin"
    assert me["team"]["type"] == "personal"

    # 重复用户名注册 → 409
    resp = requests.post(
        API_BASE + "/auth/register",
        json={
            "registerType": "personal",
            "username": env["username"],
            "password": env["password"],
            "realName": "重复用户",
        },
        timeout=60,
    )
    assert resp.status_code == 409
    assert resp.json()["code"] == 40900

    # 错误密码登录 → 401
    resp = requests.post(
        API_BASE + "/auth/login",
        json={"username": env["username"], "password": "WrongPassword1"},
        timeout=60,
    )
    assert resp.status_code == 401


def test_create_team_and_join_team_review_flow():
    admin = flows.create_team("att")
    assert admin["team"]["type"] == "team"
    invite = admin["team"]["code"]
    assert invite, "创建团队后应返回邀请码"

    username = f"att1{flows.suffix()}"
    resp = requests.post(
        API_BASE + "/auth/register",
        json={
            "registerType": "join-team",
            "inviteCode": invite,
            "username": username,
            "password": "Teach1234",
            "realName": "团队教师",
        },
        timeout=60,
    )
    body = resp.json()
    assert resp.status_code == 200 and body["code"] == 0
    assert not (body.get("data") or {}).get("token"), "加入团队待审核时不应返回 token"

    # 待审核用户不能登录
    resp = requests.post(
        API_BASE + "/auth/login",
        json={"username": username, "password": "Teach1234"},
        timeout=60,
    )
    assert resp.status_code in (401, 403)

    # 管理员审核通过
    pending = assert_ok(admin["api"].get("/admin/users", status="pending", page=1, size=50))
    target = next(u for u in pending["list"] if u["username"] == username)
    assert_ok(admin["api"].put(f"/admin/users/{target['id']}/status", {"status": "active"}))

    # 审核后登录成功，角色 teacher，且不能访问管理接口
    teacher = flows.login(username, "Teach1234")
    assert teacher["user"]["role"] == "teacher"
    resp = teacher["api"].get("/admin/users", page=1, size=10)
    assert resp.status_code == 403


def test_unauthorized_requests():
    resp = Api().get("/stats/overview")
    assert resp.status_code == 401

    resp = Api("invalid.jwt.token").get("/stats/overview")
    assert resp.status_code == 401
