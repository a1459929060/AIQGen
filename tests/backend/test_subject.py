"""学科分类体系（对应 P2）：平台学科树、知识点检索、跨学科校验。"""
from common import flows
from common.api import assert_ok
from common.db import cleanup_team

PLATFORM_SUBJECTS = [
    "数学",
    "物理",
    "语文",
    "英语",
    "化学",
    "生物",
    "思想政治",
    "历史",
    "地理",
    "信息技术",
    "通用技术",
]


def test_subject_tree_has_all_platform_subjects():
    api = flows.register_personal("ats")["api"]
    tree = assert_ok(api.get("/subjects/tree"))
    names = [s["name"] for s in tree]
    for name in PLATFORM_SUBJECTS:
        assert name in names, f"缺少平台学科：{name}"

    physics = next(s for s in tree if s["name"] == "物理")
    assert any(c["name"] == "力学" for c in physics["chapters"])
    kps = [kp["name"] for c in physics["chapters"] for kp in c["knowledgePoints"]]
    assert "力的合成与分解" in kps


def test_knowledge_points_by_subject():
    api = flows.register_personal("atk")["api"]
    kps = assert_ok(api.get("/knowledge-points", subjectId="2"))
    assert any(k["name"] == "力的合成与分解" for k in kps)


def test_generate_rejects_cross_subject_knowledge_point():
    """学科与知识点不匹配时，应在调用大模型之前被拦截（不产生 LLM 调用）。"""
    api = flows.register_personal("atc")["api"]
    resp = api.post(
        "/generate/questions",
        {
            "subjectId": "2",  # 物理
            "knowledgePointIds": ["2"],  # 数学知识点：函数的概念与表示
            "questionType": "single",
            "questionCount": 1,
            "difficulty": "easy",
            "score": 5.0,
        },
    )
    assert resp.status_code == 400
    body = resp.json()
    assert body["code"] == 40000
    assert "不匹配" in body["message"] or "不属于" in body["message"]


def test_space_can_add_private_chapter_and_kp_under_platform_subject():
    """空间管理员可在平台学科/章节下新增本空间私有章节/知识点；平台公共只读；其他空间不可见。"""
    owner = flows.create_team("atp")
    team_id = owner["user"]["teamId"]
    api = owner["api"]
    try:
        subjects = assert_ok(api.get("/admin/subjects"))
        math = next(s for s in subjects if s["name"] == "数学")
        assert math["scope"] == "platform"

        # 平台章节对本空间只读（编辑/删除应被拒绝）
        platform_chapters = assert_ok(api.get("/admin/chapters", subjectId=math["id"]))
        platform_chapter = next(c for c in platform_chapters if c["scope"] == "platform")
        resp = api.put(
            f"/admin/chapters/{platform_chapter['id']}",
            {"subjectId": math["id"], "name": "改名测试"},
        )
        assert resp.status_code == 403, resp.text

        # 在平台学科下新增章节 → 自动归属本空间（私有）
        chapter = assert_ok(api.post("/admin/chapters", {"subjectId": math["id"], "name": "测试私有章节"}))
        assert chapter["scope"] == "private"
        # 在平台章节下新增知识点 → 私有
        kp_on_platform = assert_ok(
            api.post("/admin/knowledge-points", {"chapterId": platform_chapter["id"], "name": "测试私有知识点1"})
        )
        assert kp_on_platform["scope"] == "private"
        # 在本空间私有章节下新增知识点 → 私有
        kp = assert_ok(api.post("/admin/knowledge-points", {"chapterId": chapter["id"], "name": "测试私有知识点2"}))
        assert kp["scope"] == "private"

        # 本空间树可见
        tree = assert_ok(api.get("/subjects/tree"))
        math_node = next(s for s in tree if s["name"] == "数学")
        chapter_node = next(c for c in math_node["chapters"] if c["name"] == "测试私有章节")
        assert any(k["name"] == "测试私有知识点2" for k in chapter_node["knowledgePoints"])
        platform_node = next(c for c in math_node["chapters"] if c["id"] == platform_chapter["id"])
        assert any(k["name"] == "测试私有知识点1" for k in platform_node["knowledgePoints"])

        # 知识点检索（教师端）可见本空间私有知识点
        kps = assert_ok(api.get("/knowledge-points", keyword="测试私有知识点"))
        assert {k["name"] for k in kps} == {"测试私有知识点1", "测试私有知识点2"}

        # 其他空间不可见（树、管理端列表、检索都看不到）
        other = flows.register_personal("ato")["api"]
        other_tree = assert_ok(other.get("/subjects/tree"))
        other_math = next(s for s in other_tree if s["name"] == "数学")
        names = {c["name"] for c in other_math["chapters"]}
        assert "测试私有章节" not in names
        other_platform = next(c for c in other_math["chapters"] if c["id"] == platform_chapter["id"])
        assert all(k["name"] != "测试私有知识点1" for k in other_platform["knowledgePoints"])
        other_kps = assert_ok(other.get("/knowledge-points", keyword="测试私有知识点"))
        assert other_kps == []
        other_chapters = assert_ok(other.get("/admin/chapters", subjectId=math["id"]))
        assert all(c["name"] != "测试私有章节" for c in other_chapters)

        # 本空间私有章节/知识点可正常编辑、删除（先删知识点再删章节）
        assert_ok(api.put(f"/admin/chapters/{chapter['id']}", {"subjectId": math["id"], "name": "测试私有章节改名"}))
        assert_ok(api.delete(f"/admin/knowledge-points/{kp['id']}"))
        assert_ok(api.delete(f"/admin/knowledge-points/{kp_on_platform['id']}"))
        assert_ok(api.delete(f"/admin/chapters/{chapter['id']}"))
    finally:
        cleanup_team(team_id)
