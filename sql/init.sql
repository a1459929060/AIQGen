-- =============================================================
-- AIQGen 数据库初始化脚本（可重复执行，幂等）
-- 库: aiqgen  字符集: utf8mb4 / utf8mb4_0900_ai_ci  引擎: InnoDB
-- 设计约定见 docs/06-数据库设计文档.md 与 docs/05-前后端开发约束规范.md §4
-- =============================================================

CREATE DATABASE IF NOT EXISTS aiqgen DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;
USE aiqgen;
SET NAMES utf8mb4;

-- ---------------------------------------------------------------
-- 1. team 使用空间（个人/团队）
-- ---------------------------------------------------------------
CREATE TABLE IF NOT EXISTS team (
  id         BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键',
  name       VARCHAR(100) NOT NULL COMMENT '空间名称（个人空间默认取用户昵称/用户名）',
  code       VARCHAR(16)  NOT NULL COMMENT '团队邀请码（8位随机，仅团队模式使用）',
  type       VARCHAR(20)  NOT NULL DEFAULT 'personal' COMMENT '类型: personal个人 / team团队',
  owner_id   BIGINT UNSIGNED DEFAULT NULL COMMENT '创建者用户id（空间管理员）',
  status     VARCHAR(20)  NOT NULL DEFAULT 'active' COMMENT '状态: active正常 / frozen冻结',
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (id),
  UNIQUE KEY uk_team_code (code)
) ENGINE = InnoDB COMMENT = '使用空间（个人/团队，多租户根）';

-- ---------------------------------------------------------------
-- 2. sys_user 用户
-- ---------------------------------------------------------------
CREATE TABLE IF NOT EXISTS sys_user (
  id            BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键',
  team_id       BIGINT UNSIGNED NOT NULL COMMENT '所属空间id',
  username      VARCHAR(50)  NOT NULL COMMENT '用户名（全局唯一，含软删记录）',
  password      VARCHAR(100) NOT NULL COMMENT '密码（BCrypt）',
  real_name     VARCHAR(50)  DEFAULT NULL COMMENT '真实姓名',
  email         VARCHAR(100) DEFAULT NULL COMMENT '邮箱',
  phone         VARCHAR(20)  DEFAULT NULL COMMENT '手机号',
  role          VARCHAR(20)  NOT NULL DEFAULT 'teacher' COMMENT '角色: admin（团队管理员/个人用户） / teacher（教师）',
  status        VARCHAR(20)  NOT NULL DEFAULT 'pending' COMMENT '状态: pending待审核 / active启用 / disabled禁用',
  wx_openid     VARCHAR(64)  DEFAULT NULL COMMENT '微信 openid（小程序登录绑定，可空）',
  wx_unionid    VARCHAR(64)  DEFAULT NULL COMMENT '微信 unionid（可空）',
  last_login_at DATETIME     DEFAULT NULL COMMENT '最后登录时间',
  deleted       TINYINT(1)   NOT NULL DEFAULT 0 COMMENT '逻辑删除: 0未删 / 1已删',
  created_at    DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  updated_at    DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (id),
  UNIQUE KEY uk_sys_user_username (username),
  UNIQUE KEY uk_sys_user_wx_openid (wx_openid),
  KEY idx_sys_user_team (team_id)
) ENGINE = InnoDB COMMENT = '用户（个人用户/团队管理员/教师）';

-- ---------------------------------------------------------------
-- 3. subject 学科（team_id NULL = 平台公共分类，对所有空间只读）
-- ---------------------------------------------------------------
CREATE TABLE IF NOT EXISTS subject (
  id         BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键',
  team_id    BIGINT UNSIGNED DEFAULT NULL COMMENT '空间id，NULL=平台公共分类',
  name       VARCHAR(50) NOT NULL COMMENT '学科名称',
  code       VARCHAR(20) DEFAULT NULL COMMENT '学科编码',
  sort       INT NOT NULL DEFAULT 0 COMMENT '排序（升序）',
  enabled    TINYINT(1) NOT NULL DEFAULT 1 COMMENT '启用: 0停用 / 1启用',
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  PRIMARY KEY (id),
  KEY idx_subject_team (team_id)
) ENGINE = InnoDB COMMENT = '学科（平台公共/空间私有）';

-- ---------------------------------------------------------------
-- 4. chapter 章节
-- ---------------------------------------------------------------
CREATE TABLE IF NOT EXISTS chapter (
  id         BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键',
  subject_id BIGINT UNSIGNED NOT NULL COMMENT '所属学科id',
  name       VARCHAR(100) NOT NULL COMMENT '章节名称',
  sort       INT NOT NULL DEFAULT 0 COMMENT '排序（升序）',
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  PRIMARY KEY (id),
  KEY idx_chapter_subject (subject_id)
) ENGINE = InnoDB COMMENT = '章节';

-- ---------------------------------------------------------------
-- 5. knowledge_point 知识点
-- ---------------------------------------------------------------
CREATE TABLE IF NOT EXISTS knowledge_point (
  id          BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键',
  chapter_id  BIGINT UNSIGNED NOT NULL COMMENT '所属章节id',
  subject_id  BIGINT UNSIGNED NOT NULL COMMENT '所属学科id（冗余，便于题库按学科过滤）',
  name        VARCHAR(100) NOT NULL COMMENT '知识点名称',
  description VARCHAR(500) DEFAULT NULL COMMENT '知识点说明',
  sort        INT NOT NULL DEFAULT 0 COMMENT '排序（升序）',
  created_at  DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  PRIMARY KEY (id),
  KEY idx_kp_chapter (chapter_id),
  KEY idx_kp_subject (subject_id)
) ENGINE = InnoDB COMMENT = '知识点';

-- ---------------------------------------------------------------
-- 6. question 正式题库试题（按空间隔离）
-- ---------------------------------------------------------------
CREATE TABLE IF NOT EXISTS question (
  id                 BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键',
  team_id            BIGINT UNSIGNED NOT NULL COMMENT '所属空间id（多租户）',
  subject_id         BIGINT UNSIGNED NOT NULL COMMENT '学科id',
  chapter_id         BIGINT UNSIGNED DEFAULT NULL COMMENT '章节id（可空）',
  type               VARCHAR(20)  NOT NULL COMMENT '题型: single/multiple/judge/fill/short',
  difficulty         VARCHAR(10)  NOT NULL DEFAULT 'medium' COMMENT '难度: easy/medium/hard',
  score              DECIMAL(5,1) NOT NULL DEFAULT 0.0 COMMENT '建议分值',
  stem               TEXT NOT NULL COMMENT '题干（公式用 $...$ 包裹）',
  options            JSON DEFAULT NULL COMMENT '选项[{key,text}]（单选/多选）',
  answer             TEXT NOT NULL COMMENT '答案（格式见约束规范§3：A / ["A","C"] / "T" / ["空1"] / 文本）',
  analysis           TEXT DEFAULT NULL COMMENT '解析',
  source             VARCHAR(20) NOT NULL DEFAULT 'ai' COMMENT '来源: ai/manual/variant',
  source_question_id BIGINT UNSIGNED DEFAULT NULL COMMENT '变式来源题id（source=variant 时）',
  status             VARCHAR(20) NOT NULL DEFAULT 'pending' COMMENT '状态: pending待审核/approved已通过/rejected已驳回',
  on_shelf           TINYINT(1)  NOT NULL DEFAULT 1 COMMENT '上下架: 0下架 / 1上架（组卷只取 approved+上架）',
  creator_id         BIGINT UNSIGNED NOT NULL COMMENT '创建人用户id',
  reviewer_id        BIGINT UNSIGNED DEFAULT NULL COMMENT '审核人用户id',
  reviewed_at        DATETIME DEFAULT NULL COMMENT '审核时间',
  reject_reason      VARCHAR(500) DEFAULT NULL COMMENT '驳回原因',
  deleted            TINYINT(1) NOT NULL DEFAULT 0 COMMENT '逻辑删除: 0未删 / 1已删',
  created_at         DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  updated_at         DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (id),
  KEY idx_question_team_type_status (team_id, type, status),
  KEY idx_question_team_subject_diff (team_id, subject_id, difficulty, on_shelf),
  KEY idx_question_creator (creator_id)
) ENGINE = InnoDB COMMENT = '正式题库试题';

-- ---------------------------------------------------------------
-- 7. question_knowledge 试题-知识点关联（多对多）
-- ---------------------------------------------------------------
CREATE TABLE IF NOT EXISTS question_knowledge (
  id                 BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键',
  question_id        BIGINT UNSIGNED NOT NULL COMMENT '试题id',
  knowledge_point_id BIGINT UNSIGNED NOT NULL COMMENT '知识点id',
  PRIMARY KEY (id),
  UNIQUE KEY uk_qk_question_kp (question_id, knowledge_point_id),
  KEY idx_qk_kp (knowledge_point_id)
) ENGINE = InnoDB COMMENT = '试题-知识点关联';

-- ---------------------------------------------------------------
-- 8. ai_draft AI 生成草稿题（未入正式题库）
-- ---------------------------------------------------------------
CREATE TABLE IF NOT EXISTS ai_draft (
  id                  BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键',
  team_id             BIGINT UNSIGNED NOT NULL COMMENT '所属空间id（多租户）',
  record_id           BIGINT UNSIGNED NOT NULL COMMENT '所属生成记录id',
  user_id             BIGINT UNSIGNED NOT NULL COMMENT '生成人用户id',
  seq_no              INT NOT NULL DEFAULT 0 COMMENT '批内序号（0 起）',
  subject_id          BIGINT UNSIGNED NOT NULL COMMENT '学科id',
  chapter_id          BIGINT UNSIGNED DEFAULT NULL COMMENT '章节id（可空）',
  type                VARCHAR(20)  NOT NULL COMMENT '题型',
  difficulty          VARCHAR(10)  NOT NULL DEFAULT 'medium' COMMENT '难度',
  score               DECIMAL(5,1) NOT NULL DEFAULT 0.0 COMMENT '分值',
  stem                TEXT NOT NULL COMMENT '题干',
  options             JSON DEFAULT NULL COMMENT '选项（单选/多选）',
  answer              TEXT NOT NULL COMMENT '答案',
  analysis            TEXT DEFAULT NULL COMMENT '解析',
  knowledge_point_ids JSON DEFAULT NULL COMMENT '知识点id数组（生成时约定）',
  status              VARCHAR(20) NOT NULL DEFAULT 'editing' COMMENT '草稿状态: editing编辑中/submitted已提交/discarded已废弃',
  created_at          DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  updated_at          DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (id),
  KEY idx_draft_record (record_id),
  KEY idx_draft_user (user_id)
) ENGINE = InnoDB COMMENT = 'AI 生成草稿题（未入库，教师校对编辑）';

-- ---------------------------------------------------------------
-- 9. generate_record 生成/变式调用记录
-- ---------------------------------------------------------------
CREATE TABLE IF NOT EXISTS generate_record (
  id               BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键',
  team_id          BIGINT UNSIGNED NOT NULL COMMENT '所属空间id（多租户）',
  user_id          BIGINT UNSIGNED NOT NULL COMMENT '操作人用户id',
  business_type    VARCHAR(20) NOT NULL COMMENT '业务类型: generate/regenerate/variant/template-test',
  subject_id       BIGINT UNSIGNED DEFAULT NULL COMMENT '学科id（模板测试可空）',
  params_json      TEXT DEFAULT NULL COMMENT '生成参数 JSON',
  prompt_content   TEXT DEFAULT NULL COMMENT '渲染后的提示词（审计用）',
  response_content LONGTEXT DEFAULT NULL COMMENT '大模型原始返回（审计用）',
  question_count   INT NOT NULL DEFAULT 0 COMMENT '请求生成题数',
  success_count    INT NOT NULL DEFAULT 0 COMMENT '成功题数',
  status           VARCHAR(20) NOT NULL DEFAULT 'success' COMMENT '结果: success全部成功/partial部分成功/fail失败',
  error_msg        VARCHAR(500) DEFAULT NULL COMMENT '失败原因',
  duration_ms      INT DEFAULT NULL COMMENT '耗时（毫秒）',
  model            VARCHAR(100) DEFAULT NULL COMMENT '所用模型名',
  created_at       DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  PRIMARY KEY (id),
  KEY idx_gr_user (user_id),
  KEY idx_gr_team_time (team_id, created_at)
) ENGINE = InnoDB COMMENT = 'AI 生成/变式调用记录';

-- ---------------------------------------------------------------
-- 10. prompt_template 提示词模板（team_id NULL = 平台内置）
-- ---------------------------------------------------------------
CREATE TABLE IF NOT EXISTS prompt_template (
  id             BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键',
  team_id        BIGINT UNSIGNED DEFAULT NULL COMMENT '空间id，NULL=平台内置模板',
  type           VARCHAR(20) NOT NULL COMMENT '题型: single/multiple/judge/fill/short/variant',
  name           VARCHAR(100) NOT NULL COMMENT '模板名称',
  system_prompt  TEXT NOT NULL COMMENT '系统提示词（角色设定/输出格式/约束）',
  user_prompt    TEXT NOT NULL COMMENT '用户提示词（含变量占位符 {{...}}）',
  variables_json JSON DEFAULT NULL COMMENT '变量说明 JSON',
  description    VARCHAR(500) DEFAULT NULL COMMENT '模板说明',
  builtin        TINYINT(1) NOT NULL DEFAULT 0 COMMENT '是否平台内置: 0否 / 1是（内置不可删除）',
  enabled        TINYINT(1) NOT NULL DEFAULT 1 COMMENT '启用: 0停用 / 1启用（停用回退内置模板）',
  created_at     DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  updated_at     DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (id),
  KEY idx_pt_team_type (team_id, type)
) ENGINE = InnoDB COMMENT = '提示词模板（平台内置/空间自定义）';

-- ---------------------------------------------------------------
-- 11. llm_config 大模型接口配置（team_id NULL = 平台默认）
-- ---------------------------------------------------------------
CREATE TABLE IF NOT EXISTS llm_config (
  id          BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键',
  team_id     BIGINT UNSIGNED DEFAULT NULL COMMENT '空间id，NULL=平台默认配置（生效优先级：空间配置 > 平台默认）',
  base_url    VARCHAR(255) NOT NULL COMMENT '接口地址（OpenAI 兼容）',
  api_key     VARCHAR(500) DEFAULT NULL COMMENT 'apiKey（AES 加密存储，接口返回掩码）',
  model       VARCHAR(100) NOT NULL COMMENT '模型名',
  temperature DECIMAL(3,2) NOT NULL DEFAULT 0.70 COMMENT '随机性（生成0.7/变式0.3）',
  max_tokens  INT NOT NULL DEFAULT 4096 COMMENT '单次最大输出 token',
  timeout_ms  INT NOT NULL DEFAULT 60000 COMMENT '超时（毫秒）',
  daily_quota INT NOT NULL DEFAULT 500 COMMENT '每日调用配额',
  enabled     TINYINT(1) NOT NULL DEFAULT 1 COMMENT '启用: 0停用 / 1启用',
  updated_at  DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (id),
  UNIQUE KEY uk_llm_config_team (team_id)
) ENGINE = InnoDB COMMENT = '大模型接口配置（平台默认/空间覆盖）';

-- ---------------------------------------------------------------
-- 12. llm_call_log 大模型调用日志
-- ---------------------------------------------------------------
CREATE TABLE IF NOT EXISTS llm_call_log (
  id                BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键',
  team_id           BIGINT UNSIGNED NOT NULL COMMENT '所属空间id（多租户）',
  user_id           BIGINT UNSIGNED DEFAULT NULL COMMENT '操作人用户id',
  business_type     VARCHAR(20) DEFAULT NULL COMMENT '业务类型: generate/regenerate/variant/template-test',
  template_id       BIGINT UNSIGNED DEFAULT NULL COMMENT '所用提示词模板id',
  request_content   LONGTEXT DEFAULT NULL COMMENT '请求内容（apiKey 脱敏）',
  response_content  LONGTEXT DEFAULT NULL COMMENT '返回内容',
  model             VARCHAR(100) DEFAULT NULL COMMENT '模型名',
  prompt_tokens     INT DEFAULT NULL COMMENT '输入 token 数',
  completion_tokens INT DEFAULT NULL COMMENT '输出 token 数',
  duration_ms       INT DEFAULT NULL COMMENT '耗时（毫秒）',
  status            VARCHAR(10) NOT NULL DEFAULT 'success' COMMENT '状态: success / fail',
  error_msg         VARCHAR(500) DEFAULT NULL COMMENT '失败原因',
  created_at        DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  PRIMARY KEY (id),
  KEY idx_lcl_time (created_at),
  KEY idx_lcl_team_status (team_id, status)
) ENGINE = InnoDB COMMENT = '大模型调用日志';

-- ---------------------------------------------------------------
-- 13. paper 试卷
-- ---------------------------------------------------------------
CREATE TABLE IF NOT EXISTS paper (
  id          BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键',
  team_id     BIGINT UNSIGNED NOT NULL COMMENT '所属空间id（多租户）',
  title       VARCHAR(200) NOT NULL COMMENT '试卷标题',
  description VARCHAR(500) DEFAULT NULL COMMENT '试卷说明',
  total_score DECIMAL(6,1) NOT NULL DEFAULT 0.0 COMMENT '总分',
  status      VARCHAR(20) NOT NULL DEFAULT 'draft' COMMENT '状态: draft草稿 / published已发布',
  creator_id  BIGINT UNSIGNED NOT NULL COMMENT '创建人用户id',
  deleted     TINYINT(1) NOT NULL DEFAULT 0 COMMENT '逻辑删除: 0未删 / 1已删',
  created_at  DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  updated_at  DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (id),
  KEY idx_paper_team (team_id)
) ENGINE = InnoDB COMMENT = '试卷';

-- ---------------------------------------------------------------
-- 14. paper_question 试卷题目（快照 + 排序 + 分值）
-- ---------------------------------------------------------------
CREATE TABLE IF NOT EXISTS paper_question (
  id          BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键',
  paper_id    BIGINT UNSIGNED NOT NULL COMMENT '试卷id',
  question_id BIGINT UNSIGNED NOT NULL COMMENT '题目id（逻辑引用）',
  sort        INT NOT NULL DEFAULT 0 COMMENT '题序（从 1 起，全卷唯一）',
  score       DECIMAL(5,1) NOT NULL DEFAULT 0.0 COMMENT '该题在卷中的分值',
  snapshot    JSON DEFAULT NULL COMMENT '题目快照{type,stem,options,answer,analysis,knowledgePoints,difficulty}（与题库解耦）',
  created_at  DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  PRIMARY KEY (id),
  UNIQUE KEY uk_pq_paper_sort (paper_id, sort),
  UNIQUE KEY uk_pq_paper_question (paper_id, question_id),
  KEY idx_pq_question (question_id)
) ENGINE = InnoDB COMMENT = '试卷题目（快照机制，题库变动不影响已组试卷）';

-- ---------------------------------------------------------------
-- 15. llm_quota_usage 每日配额计数（用 Redis 时此表可省）
-- ---------------------------------------------------------------
CREATE TABLE IF NOT EXISTS llm_quota_usage (
  day        DATE NOT NULL COMMENT '日期',
  team_id    BIGINT UNSIGNED NOT NULL COMMENT '空间id（0 表示平台级统计）',
  used_count INT NOT NULL DEFAULT 0 COMMENT '当日已调用次数',
  PRIMARY KEY (day, team_id)
) ENGINE = InnoDB COMMENT = '每日大模型调用配额计数';

-- =============================================================
-- 初始数据（幂等：INSERT IGNORE + 显式主键）
-- =============================================================

-- 平台默认 LLM 配置（DeepSeek，apiKey 由管理员在管理端配置）
INSERT IGNORE INTO llm_config (id, team_id, base_url, api_key, model, temperature, max_tokens, timeout_ms, daily_quota, enabled)
VALUES (1, NULL, 'https://api.deepseek.com', NULL, 'deepseek-chat', 0.70, 4096, 60000, 500, 1);

-- 平台内置提示词模板（6 条：五种题型 + 变式）
INSERT IGNORE INTO prompt_template (id, team_id, type, name, system_prompt, user_prompt, builtin, enabled, description) VALUES
(1, NULL, 'single', '单选题-默认模板',
'你是一名拥有20年命题经验的资深教师。请严格按以下要求命制高质量试题：1. 题目必须紧扣给定知识点，不超纲、无知识性错误；2. 题干表述严谨、情境真实、避免歧义；3. 选项长度接近，干扰项具有迷惑性且错误原因可解释；4. 只输出 JSON，不要输出任何解释文字，结构如下：{"questions":[{"type":"single","stem":"题干","options":[{"key":"A","text":"选项A"}],"answer":"A","analysis":"解析","knowledgePoints":["知识点"]}]}',
'请为「{{subject_name}}」命制 {{question_count}} 道{{difficulty}}难度的单选题，每题 {{score}} 分，考察知识点：{{knowledge_points}}。{{extra_requirements}}',
1, 1, '单选题批量生成'),

(2, NULL, 'multiple', '多选题-默认模板',
'你是一名拥有20年命题经验的资深教师。请严格按以下要求命制高质量多选题：1. 紧扣给定知识点，不超纲、无知识性错误；2. 题干表述严谨、情境真实；3. 正确选项 2~4 个，干扰项有迷惑性；4. 只输出 JSON，结构如下：{"questions":[{"type":"multiple","stem":"题干","options":[{"key":"A","text":"选项A"}],"answer":["A","C"],"analysis":"解析","knowledgePoints":["知识点"]}]}',
'请为「{{subject_name}}」命制 {{question_count}} 道{{difficulty}}难度的多选题，每题 {{score}} 分，考察知识点：{{knowledge_points}}。{{extra_requirements}}',
1, 1, '多选题批量生成'),

(3, NULL, 'judge', '判断题-默认模板',
'你是一名拥有20年命题经验的资深教师。请严格按以下要求命制高质量判断题：1. 紧扣给定知识点，不超纲；2. 表述明确、避免歧义；3. 只输出 JSON，结构如下：{"questions":[{"type":"judge","stem":"题干","answer":"T","analysis":"解析","knowledgePoints":["知识点"]}]}（answer 仅取 "T" 或 "F"）',
'请为「{{subject_name}}」命制 {{question_count}} 道{{difficulty}}难度的判断题，每题 {{score}} 分，考察知识点：{{knowledge_points}}。{{extra_requirements}}',
1, 1, '判断题批量生成'),

(4, NULL, 'fill', '填空题-默认模板',
'你是一名拥有20年命题经验的资深教师。请严格按以下要求命制高质量填空题：1. 紧扣给定知识点，不超纲；2. 题干空位用 ____ 标出；3. 只输出 JSON，结构如下：{"questions":[{"type":"fill","stem":"题干","answer":["答案1","答案2"],"analysis":"解析","knowledgePoints":["知识点"]}]}（answer 为数组，每个空一个答案，与空位顺序一致）',
'请为「{{subject_name}}」命制 {{question_count}} 道{{difficulty}}难度的填空题，每题 {{score}} 分，考察知识点：{{knowledge_points}}。{{extra_requirements}}',
1, 1, '填空题批量生成'),

(5, NULL, 'short', '简答题-默认模板',
'你是一名拥有20年命题经验的资深教师。请严格按以下要求命制高质量简答题：1. 紧扣给定知识点，不超纲；2. 题干情境真实、设问明确；3. 只输出 JSON，结构如下：{"questions":[{"type":"short","stem":"题干","answer":"要点式参考答案","analysis":"解析","knowledgePoints":["知识点"]}]}',
'请为「{{subject_name}}」命制 {{question_count}} 道{{difficulty}}难度的简答题，每题 {{score}} 分，考察知识点：{{knowledge_points}}。{{extra_requirements}}',
1, 1, '简答题批量生成'),

(6, NULL, 'variant', '变式题-默认模板',
'你是一名资深命题专家。请基于原题生成同考点、不同情境的变式题：1. 考察知识点与难度保持不变；2. 题干情境、数据、表述与原题不同；3. 只输出 JSON，结构如下：{"questions":[{"type":"题型","stem":"题干","options":[{"key":"A","text":"选项A"}],"answer":"答案","analysis":"解析","knowledgePoints":["知识点"]}]}',
'请基于以下原题生成 {{question_count}} 道变式题（题型：{{question_type}}，难度：{{difficulty}}）：【原题】{{original_stem}}【答案】{{original_answer}}【解析】{{original_analysis}}【知识点】{{knowledge_points}}',
1, 1, '变式题生成');

-- 示例公共学科树（平台级 team_id=NULL，所有空间可见）
INSERT IGNORE INTO subject (id, team_id, name, code, sort, enabled) VALUES
(1, NULL, '数学', 'MATH', 1, 1),
(2, NULL, '物理', 'PHYS', 2, 1);

INSERT IGNORE INTO chapter (id, subject_id, name, sort) VALUES
(1, 1, '集合与常用逻辑用语', 1),
(2, 1, '函数', 2),
(3, 1, '几何与代数', 3),
(4, 2, '力学', 1);

INSERT IGNORE INTO knowledge_point (id, chapter_id, subject_id, name, description, sort) VALUES
(1, 1, 1, '集合的概念与运算', '集合的表示、并交补运算', 1),
(2, 2, 1, '函数的概念与表示', '函数定义域、值域、解析式', 1),
(3, 2, 1, '函数的单调性与最值', '单调性判断与应用', 2),
(4, 2, 1, '函数的奇偶性', '奇偶性判断与性质', 3),
(5, 2, 1, '指数函数与对数函数', '指数对数运算与图像性质', 4),
(6, 3, 1, '平面向量的概念与运算', '向量加减、数乘、数量积', 1),
(7, 3, 1, '三角函数的概念', '任意角、弧度制、三角函数定义', 2),
(8, 4, 2, '力的合成与分解', '平行四边形定则、正交分解', 1),
(9, 4, 2, '牛顿运动定律', '牛顿三定律及应用', 2);
