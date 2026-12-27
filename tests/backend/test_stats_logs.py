"""统计看板与 LLM 调用日志（对应 P6）。"""
import pytest

from common import flows
from common.api import as_int, assert_ok
from common.db import seed_call_log, seed_generate_record, seed_question, seed_questions


@pytest.fixture
def stats_env():
    env = flows.register_personal("atst")
    team_id = env["team"]["id"]
    uid = env["user"]["id"]

    seed_questions(team_id, uid, 2, stem="统计已通过", status="approved", difficulty="easy", subject_id=1)
    seed_question(team_id, uid, stem="统计待审核", status="pending", subject_id=1)
    seed_generate_record(team_id, uid, status="success", question_count=2, success_count=2, duration_ms=1000)
    seed_generate_record(team_id, uid, status="fail", question_count=1, success_count=0, duration_ms=500)
    seed_call_log(
        team_id,
        uid,
        request_content="统计测试请求内容",
        response_content="统计测试响应内容",
        prompt_tokens=10,
        completion_tokens=20,
        duration_ms=300,
    )
    return env


def test_teacher_stats(stats_env):
    stats = assert_ok(stats_env["api"].get("/stats/overview"))
    assert stats["questionTotal"] == 3
    assert stats["questionApproved"] == 2
    assert stats["questionPending"] == 1
    assert stats["questionRejected"] == 0
    assert stats["paperTotal"] == 0
    assert stats["genTotal"] == 2
    assert stats["genSuccess"] == 1
    assert stats["genToday"] == 2
    assert stats["genSuccessRate"] == pytest.approx(50.0)
    assert stats["genTotalQuestions"] == 3
    assert len(stats["recentDays"]) == 7
    assert stats["recentDays"][-1]["count"] == 2


def test_admin_stats(stats_env):
    stats = assert_ok(stats_env["api"].get("/admin/stats/overview"))
    assert stats["userTotal"] == 1
    assert stats["userActive"] == 1
    assert stats["questionTotal"] == 3
    assert stats["questionApproved"] == 2
    assert stats["questionPending"] == 1
    assert stats["genTotal"] == 2
    assert stats["genSuccess"] == 1
    assert stats["genSuccessRate"] == pytest.approx(50.0)
    assert stats["llmTotalCalls"] == 1
    assert stats["llmTodayCalls"] == 1
    assert as_int(stats["llmTotalTokens"]) == 30
    assert as_int(stats["llmAvgDurationMs"]) == 300
    assert any(d["name"] == "数学" and d["count"] == 3 for d in stats["subjectDist"])
    assert len(stats["callTrend"]) == 7


def test_call_logs_list_and_detail(stats_env):
    api = stats_env["api"]
    logs = assert_ok(api.get("/admin/llm/call-logs", page=1, size=10))
    assert as_int(logs["total"]) == 1
    item = logs["list"][0]
    assert item["businessType"] == "generate"
    assert item["creatorName"]

    detail = assert_ok(api.get(f"/admin/llm/call-logs/{item['id']}"))
    assert "统计测试请求内容" in detail["requestContent"]
    assert "统计测试响应内容" in detail["responseContent"]

    # 关键词筛选命中/不命中
    hit = assert_ok(api.get("/admin/llm/call-logs", keyword="统计测试请求", page=1, size=10))
    assert as_int(hit["total"]) == 1
    miss = assert_ok(api.get("/admin/llm/call-logs", keyword="不存在的关键词xyz", page=1, size=10))
    assert as_int(miss["total"]) == 0

    # 普通教师不能访问管理端日志
    admin = flows.create_team("atlog")
    teacher = flows.add_teacher(admin["api"], admin["team"]["code"], prefix="atlog1")
    assert teacher["api"].get("/admin/llm/call-logs", page=1, size=5).status_code == 403
