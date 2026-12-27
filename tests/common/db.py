"""数据库辅助（仅测试使用）：为确定性用例准备数据、测试结束后清理。"""
from __future__ import annotations

import json

import pymysql

from .config import DB_HOST, DB_PORT, DB_USER, DB_PASSWORD, DB_NAME


def _connect():
    return pymysql.connect(
        host=DB_HOST,
        port=DB_PORT,
        user=DB_USER,
        password=DB_PASSWORD,
        database=DB_NAME,
        charset="utf8mb4",
        autocommit=True,
        cursorclass=pymysql.cursors.DictCursor,
    )


def execute(sql: str, args=None):
    with _connect() as conn:
        with conn.cursor() as cur:
            cur.execute(sql, args or ())
            return cur.lastrowid


def fetch_one(sql: str, args=None):
    with _connect() as conn:
        with conn.cursor() as cur:
            cur.execute(sql, args or ())
            return cur.fetchone()


def fetch_all(sql: str, args=None):
    with _connect() as conn:
        with conn.cursor() as cur:
            cur.execute(sql, args or ())
            return cur.fetchall()


OPTIONS_JSON = json.dumps(
    [
        {"key": "A", "text": "选项A"},
        {"key": "B", "text": "选项B"},
        {"key": "C", "text": "选项C"},
        {"key": "D", "text": "选项D"},
    ],
    ensure_ascii=False,
)


def seed_question(
    team_id: int,
    user_id: int,
    *,
    subject_id: int = 1,
    chapter_id: int | None = None,
    qtype: str = "single",
    difficulty: str = "easy",
    score: float = 5.0,
    status: str = "approved",
    on_shelf: int = 1,
    stem: str = "自动化测试题",
    kp_ids: list[int] | None = None,
) -> int:
    """直接插入一道题目（默认已通过+上架），返回题目 id。"""
    options = OPTIONS_JSON if qtype in ("single", "multiple") else None
    if qtype == "single":
        answer = "A"
    elif qtype == "judge":
        answer = "T"
    elif qtype == "short":
        answer = "自动化测试参考答案"
    elif qtype == "multiple":
        answer = json.dumps(["A", "B"], ensure_ascii=False)
    elif qtype == "fill":
        answer = json.dumps(["答案一", "答案二"], ensure_ascii=False)
    else:
        raise ValueError(f"不支持的题型: {qtype}")

    qid = execute(
        """INSERT INTO question
           (team_id, subject_id, chapter_id, type, difficulty, score, stem, options, answer,
            analysis, source, status, on_shelf, creator_id)
           VALUES (%s,%s,%s,%s,%s,%s,%s,%s,%s,%s,'manual',%s,%s,%s)""",
        (
            team_id,
            subject_id,
            chapter_id,
            qtype,
            difficulty,
            score,
            stem,
            options,
            answer,
            "自动化测试解析",
            status,
            on_shelf,
            user_id,
        ),
    )
    for kp in kp_ids or []:
        execute(
            "INSERT IGNORE INTO question_knowledge (question_id, knowledge_point_id) VALUES (%s,%s)",
            (qid, kp),
        )
    return qid


def seed_questions(team_id: int, user_id: int, count: int, **kwargs) -> list[int]:
    """批量插入题目（题干自动加序号），返回 id 列表。"""
    stem = kwargs.pop("stem", "自动化测试题")
    return [
        seed_question(team_id, user_id, stem=f"{stem}-{i + 1}", **kwargs)
        for i in range(count)
    ]


def seed_generate_record(
    team_id: int,
    user_id: int,
    *,
    business_type: str = "generate",
    status: str = "success",
    question_count: int = 1,
    success_count: int = 1,
    duration_ms: int = 1000,
) -> int:
    return execute(
        """INSERT INTO generate_record
           (team_id, user_id, business_type, subject_id, question_count, success_count, status, duration_ms, model)
           VALUES (%s,%s,%s,1,%s,%s,%s,%s,'deepseek-chat')""",
        (team_id, user_id, business_type, question_count, success_count, status, duration_ms),
    )


def seed_call_log(
    team_id: int,
    user_id: int,
    *,
    business_type: str = "generate",
    status: str = "success",
    request_content: str = "自动化测试请求内容",
    response_content: str = "自动化测试响应内容",
    prompt_tokens: int = 10,
    completion_tokens: int = 20,
    duration_ms: int = 500,
) -> int:
    return execute(
        """INSERT INTO llm_call_log
           (team_id, user_id, business_type, request_content, response_content, model,
            prompt_tokens, completion_tokens, duration_ms, status)
           VALUES (%s,%s,%s,%s,%s,'deepseek-chat',%s,%s,%s,%s)""",
        (
            team_id,
            user_id,
            business_type,
            request_content,
            response_content,
            prompt_tokens,
            completion_tokens,
            duration_ms,
            status,
        ),
    )


def cleanup_team(team_id: int) -> None:
    """删除某个测试空间及其全部业务数据（无外键，按依赖顺序清理）。"""
    with _connect() as conn:
        with conn.cursor() as cur:
            cur.execute(
                "DELETE FROM paper_question WHERE paper_id IN (SELECT id FROM paper WHERE team_id = %s)",
                (team_id,),
            )
            cur.execute(
                "DELETE FROM question_knowledge WHERE question_id IN (SELECT id FROM question WHERE team_id = %s)",
                (team_id,),
            )
            cur.execute(
                "DELETE FROM question_knowledge WHERE knowledge_point_id IN (SELECT id FROM knowledge_point WHERE team_id = %s)",
                (team_id,),
            )
            for table in (
                "ai_draft",
                "generate_record",
                "llm_call_log",
                "paper",
                "question",
                "sys_user",
                "knowledge_point",
                "chapter",
                "subject",
            ):
                cur.execute(f"DELETE FROM {table} WHERE team_id = %s", (team_id,))
            try:
                cur.execute("DELETE FROM llm_quota_usage WHERE team_id = %s", (team_id,))
            except Exception:
                pass
            cur.execute("DELETE FROM team WHERE id = %s", (team_id,))
