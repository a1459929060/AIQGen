"""大模型配置（对应 P3/P6）：管理员可读、apiKey 只返回掩码、教师无权访问。"""
from common import flows
from common.api import assert_ok


def test_llm_config_masked_and_admin_only():
    admin = flows.create_team("atlc")
    resp = admin["api"].get("/admin/llm/config")
    if resp.status_code == 200:
        data = assert_ok(resp)
        # 未配置 apiKey 时字段会被 Jackson(non_null) 省略；配置后只返回掩码
        assert data.get("apiKeyMasked") in (None, "****")
        assert data["dailyQuota"] >= 0
        assert data["model"]
    else:
        # 平台尚未配置大模型时的明确报错
        assert resp.status_code in (404, 409)
        assert "尚未配置" in resp.json()["message"]

    teacher = flows.add_teacher(admin["api"], admin["team"]["code"], prefix="atlc1")
    resp = teacher["api"].get("/admin/llm/config")
    assert resp.status_code == 403
