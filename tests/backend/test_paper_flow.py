"""试卷：手动/自动组卷、排序改分、发布、权限、导出（对应 P5）。"""
import pytest
import requests

from common import flows
from common.api import Api, assert_ok
from common.config import API_BASE
from common.db import seed_question, seed_questions


@pytest.fixture
def paper_env():
    env = flows.register_personal("atpa")
    team_id = env["team"]["id"]
    user_id = env["user"]["id"]
    ids = seed_questions(team_id, user_id, 2, qtype="single", difficulty="easy", stem="单选题-易", subject_id=1, kp_ids=[2])
    ids += seed_questions(team_id, user_id, 2, qtype="single", difficulty="medium", stem="单选题-中", subject_id=1, kp_ids=[2])
    ids += seed_questions(team_id, user_id, 2, qtype="judge", difficulty="easy", stem="判断题-易", subject_id=1, kp_ids=[2])
    env["question_ids"] = ids
    return env


def test_manual_paper_update_publish_and_export(paper_env):
    api = paper_env["api"]
    qids = paper_env["question_ids"]

    paper = assert_ok(api.post("/papers", {"title": "自动化测试卷", "questionIds": qids[:2]}))
    assert paper["status"] == "draft"
    assert len(paper["questions"]) == 2
    assert paper["totalScore"] == pytest.approx(10.0)
    # 题目 id 为 Long，JSON 中是字符串
    assert [q["questionId"] for q in paper["questions"]] == [str(i) for i in qids[:2]]

    # 调整顺序与分值
    items = [{"questionId": qids[1], "score": 7.0}, {"questionId": qids[0], "score": 8.0}]
    updated = assert_ok(api.put(f"/papers/{paper['id']}", {"items": items}))
    assert [q["questionId"] for q in updated["questions"]] == [str(i) for i in (qids[1], qids[0])]
    assert updated["totalScore"] == pytest.approx(15.0)

    # 发布
    published = assert_ok(api.put(f"/papers/{paper['id']}/status", {"status": "published"}))
    assert published["status"] == "published"

    # 列表与详情
    listing = assert_ok(api.get("/papers", page=1, size=10))
    assert paper["id"] in {p["id"] for p in listing["list"]}
    detail = assert_ok(api.get(f"/papers/{paper['id']}"))
    assert detail["questionCount"] == 2

    # 导出：docx / pdf、学生卷 / 教师卷（Bearer 头）
    for fmt, magic in (("docx", b"PK"), ("pdf", b"%PDF")):
        for include in ("false", "true"):
            resp = api.get(f"/papers/{paper['id']}/export", format=fmt, includeAnswer=include)
            assert resp.status_code == 200, f"{fmt} 导出失败：{resp.text[:200]}"
            assert resp.content[: len(magic)] == magic, f"{fmt} 导出内容不是合法文件"
            assert len(resp.content) > 500
            disposition = resp.headers.get("content-disposition", "")
            assert "attachment" in disposition and "filename" in disposition

    # 直链下载（?token=，用于前端 iframe 回退）
    direct = Api().get(
        f"/papers/{paper['id']}/export",
        format="pdf",
        includeAnswer="true",
        token=paper_env["token"],
    )
    assert direct.status_code == 200
    assert direct.content[:4] == b"%PDF"

    # 不带 token 的直链 → 401
    resp = requests.get(
        f"{API_BASE}/papers/{paper['id']}/export",
        params={"format": "docx"},
        timeout=60,
    )
    assert resp.status_code == 401


def test_paper_permissions_and_delete_protection(paper_env):
    owner = paper_env["api"]
    qid = paper_env["question_ids"][0]
    paper = assert_ok(owner.post("/papers", {"title": "权限测试卷-自动化", "questionIds": [qid]}))

    # 其他空间用户不可见（租户隔离）
    other = flows.register_personal("atpz")
    assert other["api"].get(f"/papers/{paper['id']}").status_code == 404
    assert other["api"].put(f"/papers/{paper['id']}", {"title": "越权修改"}).status_code == 404

    # 题目被试卷引用 → 禁止删除；删除试卷后可删
    resp = owner.delete(f"/questions/{qid}")
    assert resp.status_code == 409
    assert_ok(owner.delete(f"/papers/{paper['id']}"))
    assert_ok(owner.delete(f"/questions/{qid}"))


def test_auto_paper(paper_env):
    api = paper_env["api"]
    result = assert_ok(
        api.post(
            "/papers/auto",
            {
                "title": "自动组卷-自动化测试",
                "subjectId": "1",
                "sections": [{"type": "single", "count": 3, "score": 2.0}],
                "difficultyRatio": {"easy": 40, "medium": 40, "hard": 20},
            },
        )
    )
    paper = result["paper"]
    assert isinstance(result["notes"], list)
    assert 1 <= len(paper["questions"]) <= 3
    assert all(q["type"] == "single" for q in paper["questions"])
    # 只从「已通过 + 已上架」中抽取：本空间没有 hard 单选题 → 应给出题池不足提示
    assert any("不足" in n for n in result["notes"])
    assert paper["totalScore"] == pytest.approx(2.0 * len(paper["questions"]))


def test_auto_paper_validation(paper_env):
    api = paper_env["api"]

    # 难度比例之和 ≠ 100
    resp = api.post(
        "/papers/auto",
        {
            "title": "非法比例",
            "subjectId": "1",
            "sections": [{"type": "single", "count": 2, "score": 2.0}],
            "difficultyRatio": {"easy": 10, "medium": 10, "hard": 10},
        },
    )
    assert resp.status_code == 400

    # 非法题型
    resp = api.post(
        "/papers/auto",
        {
            "title": "非法题型",
            "subjectId": "1",
            "sections": [{"type": "essay", "count": 2, "score": 2.0}],
        },
    )
    assert resp.status_code == 400

    # 题池为空（该空间没有简答题）→ 409
    resp = api.post(
        "/papers/auto",
        {
            "title": "空题池",
            "subjectId": "1",
            "sections": [{"type": "short", "count": 1, "score": 2.0}],
        },
    )
    assert resp.status_code == 409
