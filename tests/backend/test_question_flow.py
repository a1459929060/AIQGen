"""题库管理与团队审核流（对应 P4）。"""
from common import flows
from common.api import assert_ok
from common.db import seed_question


def test_question_scope_review_and_edit_flow(team_env):
    team_id = team_env["team_id"]
    admin = team_env["admin"]["api"]
    teacher = team_env["teacher"]["api"]
    teacher2 = team_env["teacher2"]["api"]
    teacher_id = team_env["teacher"]["user"]["id"]

    q_approved = seed_question(team_id, teacher_id, stem="已通过题-自动化", status="approved", subject_id=1, kp_ids=[2])
    q_pending = seed_question(team_id, teacher_id, stem="待审核题-自动化", status="pending", subject_id=1, kp_ids=[2])

    # 正式题库只含 approved
    all_page = assert_ok(teacher.get("/questions", scope="all", page=1, size=20))
    ids_all = {q["id"] for q in all_page["list"]}
    assert str(q_approved) in ids_all
    assert str(q_pending) not in ids_all

    # 「我的题目」含 pending
    mine = assert_ok(teacher.get("/questions", scope="mine", page=1, size=20))
    ids_mine = {q["id"] for q in mine["list"]}
    assert {str(q_approved), str(q_pending)} <= ids_mine

    # 待审核队列可见
    pending_page = assert_ok(admin.get("/admin/questions", status="pending", page=1, size=20))
    assert str(q_pending) in {q["id"] for q in pending_page["list"]}

    # 通过审核 → 进入正式题库
    assert_ok(admin.put(f"/admin/questions/{q_pending}/review", {"decision": "approve"}))
    assert assert_ok(admin.get(f"/questions/{q_pending}"))["status"] == "approved"

    # 驳回（必须带原因），教师可看到驳回原因
    q_rejected = seed_question(team_id, teacher_id, stem="待驳回题-自动化", status="pending", subject_id=1)
    assert_ok(admin.put(f"/admin/questions/{q_rejected}/review", {"decision": "reject", "reason": "选项不严谨"}))
    rejected = assert_ok(teacher.get("/questions", scope="mine", status="rejected", page=1, size=20))
    target = next((q for q in rejected["list"] if q["id"] == str(q_rejected)), None)
    assert target is not None
    assert target["rejectReason"] == "选项不严谨"

    # 教师修改被驳回题 → 团队空间回退 pending
    fixed = assert_ok(
        teacher.put(
            f"/questions/{q_rejected}",
            {
                "stem": "修改后的题干",
                "options": [{"key": "A", "text": "选项A"}, {"key": "B", "text": "选项B"}],
                "answer": "A",
                "analysis": "解析",
                "difficulty": "medium",
                "score": 6.0,
                "knowledgePointIds": [2],
            },
        )
    )
    assert fixed["status"] == "pending"

    # 其他教师越权编辑 → 403
    resp = teacher2.put(
        f"/questions/{q_approved}",
        {"stem": "越权修改", "answer": "A", "difficulty": "easy", "score": 5.0},
    )
    assert resp.status_code == 403

    # 上下架（创建者）
    assert_ok(teacher.put(f"/questions/{q_pending}/shelf", {"onShelf": False}))
    assert assert_ok(teacher.get(f"/questions/{q_pending}"))["onShelf"] == 0


def test_question_detail_visibility(team_env):
    team_id = team_env["team_id"]
    teacher = team_env["teacher"]["api"]
    teacher2 = team_env["teacher2"]["api"]
    teacher_id = team_env["teacher"]["user"]["id"]

    q_pending = seed_question(team_id, teacher_id, stem="待审核可见性-自动化", status="pending", subject_id=1)

    # 他人不可见未通过的题，但创建者可见
    assert teacher2.get(f"/questions/{q_pending}").status_code == 403
    assert assert_ok(teacher.get(f"/questions/{q_pending}"))["status"] == "pending"


def test_question_delete_blocked_when_referenced(team_env):
    team_id = team_env["team_id"]
    admin = team_env["admin"]["api"]
    teacher = team_env["teacher"]["api"]
    teacher_id = team_env["teacher"]["user"]["id"]

    qid = seed_question(team_id, teacher_id, stem="被试卷引用题-自动化", status="approved", subject_id=1)
    paper = assert_ok(admin.post("/papers", {"title": "清理测试试卷-自动化", "questionIds": [qid]}))

    # 被试卷引用时禁止删除
    resp = teacher.delete(f"/questions/{qid}")
    assert resp.status_code == 409
    assert "试卷" in resp.json()["message"]

    # 删除试卷后可以删除
    assert_ok(admin.delete(f"/papers/{paper['id']}"))
    assert_ok(teacher.delete(f"/questions/{qid}"))
