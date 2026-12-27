"""测试创建的空间 id 登记表：session 结束时统一清理，避免污染开发库。"""
from __future__ import annotations

TEAM_IDS: list[int] = []


def track_team(team_id: int | None) -> None:
    if team_id is None:
        return
    team_id = int(team_id)
    if team_id not in TEAM_IDS:
        TEAM_IDS.append(team_id)
