"""真实大模型调用测试（默认跳过，加 --run-llm 运行）。

需要：
- 后端运行中；
- 平台（或空间）已配置可用的 LLM apiKey 与网络；
- 会消耗真实调用配额，所以默认不参与常规回归。
"""
import pytest

from common import flows
from common.api import as_int, assert_ok


@pytest.mark.llm
def test_real_generation_submit_and_log():
    env = flows.register_personal("atg")
    api = env["api"]

    resp = api.post(
        "/generate/questions",
        {
            "subjectId": "5",  # 化学
            "knowledgePointIds": ["27"],  # 物质的量
            "questionType": "single",
            "questionCount": 1,
            "difficulty": "easy",
            "score": 5.0,
        },
        timeout=120,
    )
    data = assert_ok(resp)
    assert data["successCount"] == 1
    assert len(data["questions"]) == 1
    record_id = data["recordId"]
    seq_nos = [q["seqNo"] for q in data["questions"]]

    # 提交入库（个人空间直接 approved）
    submitted = assert_ok(api.post("/questions/submit", {"recordId": record_id, "seqNos": seq_nos}))
    assert submitted >= 1

    mine = assert_ok(api.get("/questions", scope="mine", page=1, size=5))
    assert as_int(mine["total"]) >= 1

    # 管理端应能看到本次 LLM 调用日志
    logs = assert_ok(api.get("/admin/llm/call-logs", page=1, size=5))
    assert as_int(logs["total"]) >= 1
