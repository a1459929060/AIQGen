"""后端接口测试公共 fixture。"""
import pytest

from common import flows


@pytest.fixture
def team_env():
    """团队空间：管理员 + 两名已审核通过的教师（注册/审核均走真实接口）。"""
    admin = flows.create_team("atq")
    invite = admin["team"]["code"]
    teacher = flows.add_teacher(admin["api"], invite, prefix="atq1")
    teacher2 = flows.add_teacher(admin["api"], invite, prefix="atq2")
    return {
        "admin": admin,
        "teacher": teacher,
        "teacher2": teacher2,
        "team_id": admin["user"]["teamId"],
        "invite": invite,
    }


@pytest.fixture
def personal_env():
    """个人空间用户。"""
    return flows.register_personal("atp")
