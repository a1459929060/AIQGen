"""学科分类体系（对应 P2）：平台学科树、知识点检索、跨学科校验。"""
from common import flows
from common.api import assert_ok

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
