"""前端端到端测试（Python Playwright）。

覆盖：
1. 页面登录 → 菜单 → 统计看板渲染；
2. AI 出题页：学科选「物理」后知识点可选（回归：曾出现物理知识点点不动的问题）；
3. 试卷管理页：导出下拉 → Word 学生卷 → 浏览器触发文件下载（强制走直链回退路径）。
"""
import re

import pytest

from common import flows
from common.api import assert_ok
from common.config import WEB_BASE
from common.db import seed_question

pytestmark = pytest.mark.e2e


def test_login_menu_and_stats_page(page, ui_login):
    env = flows.register_personal("ate")
    ui_login(env)

    for menu in ("首页", "AI 出题", "生成记录", "题库管理", "试卷管理", "统计看板"):
        assert page.get_by_role("menuitem", name=menu).count() >= 1, f"缺少菜单：{menu}"

    page.get_by_role("menuitem", name="统计看板").click()
    page.wait_for_url(re.compile(r"/teacher/stats"))
    page.get_by_text("我的题目").wait_for(timeout=10000)
    page.get_by_text("题目总数").wait_for(timeout=10000)


def test_physics_knowledge_point_selectable(page, ui_login):
    env = flows.register_personal("atekp")
    ui_login(env)
    page.goto(WEB_BASE + "/teacher/generate")

    # 学科 → 物理
    subject_select = page.locator('.el-form-item:has(.el-form-item__label:text-is("学科")) .el-select').first
    subject_select.click()
    page.locator(".el-select-dropdown:visible .el-select-dropdown__item").filter(has_text="物理").first.click()

    # 知识点 → 物理·力学 下应有「力的合成与分解」
    kp_select = page.locator('.el-form-item:has(.el-form-item__label:text-is("知识点")) .el-select').first
    kp_select.click()
    options = page.locator(".el-select-dropdown:visible .el-select-dropdown__item")
    physics_kp = options.filter(has_text="力的合成与分解").first
    physics_kp.wait_for(timeout=10000)
    assert options.filter(has_text="力的合成与分解").count() >= 1
    physics_kp.click()

    # 选中后表单里出现该知识点
    form_item = page.locator('.el-form-item:has(.el-form-item__label:text-is("知识点"))').first
    form_item.get_by_text("力的合成与分解").first.wait_for(timeout=5000)


def test_export_download_from_papers_page(page, ui_login):
    env = flows.register_personal("atex")
    team_id = env["team"]["id"]
    uid = env["user"]["id"]
    qid = seed_question(team_id, uid, stem="导出测试题-自动化", status="approved", subject_id=1, kp_ids=[2])
    paper = assert_ok(env["api"].post("/papers", {"title": "导出测试卷-自动化", "questionIds": [qid]}))

    # 强制走「直链 + 隐藏 iframe」回退路径：无头环境下不弹系统保存对话框
    page.add_init_script(
        "Object.defineProperty(window, 'showSaveFilePicker', { value: undefined, configurable: true });"
    )
    ui_login(env)
    page.goto(WEB_BASE + "/teacher/papers")
    page.get_by_text("导出测试卷-自动化").wait_for(timeout=10000)

    row = page.locator(".el-table__row").filter(has_text="导出测试卷-自动化").first
    row.locator("button:has-text('导出')").first.click()
    with page.expect_download(timeout=60000) as download_info:
        page.locator(".el-dropdown-menu__item:visible").filter(has_text="Word 学生卷").first.click()

    download = download_info.value
    data = download.path().read_bytes()
    assert data[:2] == b"PK", "导出的 Word 文件应以 PK 开头"
    assert len(data) > 500
    assert "学生卷" in download.suggested_filename
    assert download.suggested_filename.endswith(".docx")
    assert paper["title"] in download.suggested_filename
