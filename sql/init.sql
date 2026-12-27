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
  team_id    BIGINT UNSIGNED DEFAULT NULL COMMENT '所属空间id（NULL=平台公共只读 / 非空=空间私有）',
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
  team_id     BIGINT UNSIGNED DEFAULT NULL COMMENT '所属空间id（NULL=平台公共只读 / 非空=空间私有）',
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
-- 说明：仅在不存在平台默认配置（team_id IS NULL）时插入，避免重复执行脚本产生多条
--       平台配置（否则可能读到无 apiKey 的空行，报"尚未配置 apiKey"）
INSERT INTO llm_config (team_id, base_url, api_key, model, temperature, max_tokens, timeout_ms, daily_quota, enabled)
SELECT NULL, 'https://api.deepseek.com', NULL, 'deepseek-chat', 0.70, 8192, 60000, 500, 1
WHERE NOT EXISTS (SELECT 1 FROM (SELECT 1 FROM llm_config WHERE team_id IS NULL) x);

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
'你是一名资深命题专家。请基于原题生成同考点、不同情境的变式题：1. 考察知识点与难度保持不变；2. 题干情境、数据、表述与原题不同；3. type 字段必须使用英文枚举：single（单选）、multiple（多选）、judge（判断）、fill（填空）、short（简答），且与要求的题型一致；4. 只输出 JSON，不要输出任何解释文字，结构如下：{"questions":[{"type":"single","stem":"题干","options":[{"key":"A","text":"选项A"}],"answer":"A","analysis":"解析","knowledgePoints":["知识点"]}]}',
'请基于以下原题生成 {{question_count}} 道变式题（题型：{{question_type}}，难度：{{difficulty}}）：【原题】{{original_stem}}【答案】{{original_answer}}【解析】{{original_analysis}}【知识点】{{knowledge_points}}',
1, 1, '变式题生成');

-- 示例公共学科树（平台级 team_id=NULL，所有空间可见）— 高中全学科
INSERT IGNORE INTO subject (id, team_id, name, code, sort, enabled) VALUES
(1, NULL, '数学', 'MATH', 1, 1),
(2, NULL, '物理', 'PHYS', 2, 1),
(3, NULL, '语文', 'CHIN', 3, 1),
(4, NULL, '英语', 'ENG', 4, 1),
(5, NULL, '化学', 'CHEM', 5, 1),
(6, NULL, '生物', 'BIOL', 6, 1),
(7, NULL, '思想政治', 'POLIT', 7, 1),
(8, NULL, '历史', 'HIST', 8, 1),
(9, NULL, '地理', 'GEO', 9, 1),
(10, NULL, '信息技术', 'IT', 10, 1),
(11, NULL, '通用技术', 'GEN', 11, 1);

INSERT IGNORE INTO chapter (id, subject_id, name, sort) VALUES
-- 数学
(1, 1, '集合与常用逻辑用语', 1),
(2, 1, '函数', 2),
(3, 1, '几何与代数', 3),
(32, 1, '数列', 4),
(33, 1, '概率与统计', 5),
-- 物理
(4, 2, '力学', 1),
(34, 2, '运动学', 2),
(35, 2, '电磁学', 3),
-- 语文
(5, 3, '现代文阅读', 1),
(6, 3, '古诗文阅读', 2),
(7, 3, '写作与语言运用', 3),
-- 英语
(8, 4, '语法与词汇', 1),
(9, 4, '阅读理解', 2),
(10, 4, '写作', 3),
-- 化学
(11, 5, '化学基本概念', 1),
(12, 5, '元素化合物', 2),
(13, 5, '化学反应原理', 3),
-- 生物
(14, 6, '分子与细胞', 1),
(15, 6, '遗传与进化', 2),
(16, 6, '稳态与调节', 3),
-- 思想政治
(17, 7, '经济生活', 1),
(18, 7, '政治生活', 2),
(19, 7, '哲学与文化', 3),
-- 历史
(20, 8, '中国古代史', 1),
(21, 8, '中国近现代史', 2),
(22, 8, '世界史', 3),
-- 地理
(23, 9, '自然地理', 1),
(24, 9, '人文地理', 2),
(25, 9, '区域地理', 3),
-- 信息技术
(26, 10, '数据与编码', 1),
(27, 10, '算法与程序', 2),
(28, 10, '网络与安全', 3),
-- 通用技术
(29, 11, '技术与设计', 1),
(30, 11, '结构与流程', 2),
(31, 11, '系统与控制', 3);

INSERT IGNORE INTO knowledge_point (id, chapter_id, subject_id, name, description, sort) VALUES
-- 数学
(1, 1, 1, '集合的概念与运算', '集合的表示、并交补运算', 1),
(2, 2, 1, '函数的概念与表示', '函数定义域、值域、解析式', 1),
(3, 2, 1, '函数的单调性与最值', '单调性判断与应用', 2),
(4, 2, 1, '函数的奇偶性', '奇偶性判断与性质', 3),
(5, 2, 1, '指数函数与对数函数', '指数对数运算与图像性质', 4),
(6, 3, 1, '平面向量的概念与运算', '向量加减、数乘、数量积', 1),
(7, 3, 1, '三角函数的概念', '任意角、弧度制、三角函数定义', 2),
(77, 32, 1, '等差数列', '通项公式与前 n 项和', 1),
(78, 32, 1, '等比数列', '通项公式与前 n 项和', 2),
(79, 33, 1, '随机事件的概率', '古典概型、条件概率', 1),
(80, 33, 1, '统计与抽样', '抽样方法、用样本估计总体', 2),
-- 物理
(8, 4, 2, '力的合成与分解', '平行四边形定则、正交分解', 1),
(9, 4, 2, '牛顿运动定律', '牛顿三定律及应用', 2),
(81, 34, 2, '匀变速直线运动规律', '速度、位移与时间关系', 1),
(82, 35, 2, '静电场', '电场强度、电势、电容器', 1),
(83, 35, 2, '恒定电流', '欧姆定律、电功率、电路', 2),
-- 语文
(10, 5, 3, '论述类文本阅读', '论点、论据与论证方法', 1),
(11, 5, 3, '文学类文本阅读', '小说、散文的人物与主题', 2),
(12, 5, 3, '实用类文本阅读', '信息筛选与整合', 3),
(13, 6, 3, '文言文阅读', '实词、虚词、翻译与文意', 1),
(14, 6, 3, '古代诗歌鉴赏', '意象、手法与情感', 2),
(15, 6, 3, '名篇名句默写', '常见古诗文默写', 3),
(16, 7, 3, '作文审题立意', '材料作文的审题与立意', 1),
(17, 7, 3, '病句辨析与修改', '语病类型与修改', 2),
(18, 7, 3, '语言衔接与得体', '语段衔接、表达得体', 3),
-- 英语
(19, 8, 4, '时态与语态', '常见时态与被动语态', 1),
(20, 8, 4, '非谓语动词', '不定式、动名词、分词', 2),
(21, 8, 4, '从句与连词', '定语从句、名词性从句、状语从句', 3),
(22, 9, 4, '细节理解题', '定位信息与细节比对', 1),
(23, 9, 4, '推理判断题', '根据文意进行推断', 2),
(24, 9, 4, '主旨大意题', '概括段落与全文主旨', 3),
(25, 10, 4, '应用文写作', '书信、通知、演讲稿', 1),
(26, 10, 4, '读后续写', '情节续写与语言表达', 2),
-- 化学
(27, 11, 5, '物质的量', '摩尔、摩尔质量、气体摩尔体积', 1),
(28, 11, 5, '氧化还原反应', '化合价升降、电子转移', 2),
(29, 11, 5, '离子反应', '离子方程式与离子共存', 3),
(30, 12, 5, '钠及其化合物', '钠、氧化钠、过氧化钠、碳酸钠', 1),
(31, 12, 5, '铁及其化合物', '铁、铁的氧化物与氢氧化物', 2),
(32, 12, 5, '氯及其化合物', '氯气、次氯酸、漂白粉', 3),
(33, 13, 5, '化学反应速率与平衡', '影响速率因素、平衡移动', 1),
(34, 13, 5, '电化学基础', '原电池与电解池', 2),
-- 生物
(35, 14, 6, '细胞的分子组成', '蛋白质、核酸、糖类与脂质', 1),
(36, 14, 6, '细胞的结构与功能', '细胞器、细胞膜、细胞核', 2),
(37, 14, 6, '细胞代谢', '酶与 ATP、呼吸作用、光合作用', 3),
(38, 15, 6, '孟德尔遗传规律', '分离定律与自由组合定律', 1),
(39, 15, 6, '基因的本质与表达', 'DNA、基因表达、变异', 2),
(40, 15, 6, '生物的进化', '自然选择与物种形成', 3),
(41, 16, 6, '神经调节', '反射弧、兴奋的传导', 1),
(42, 16, 6, '体液调节', '激素调节与血糖平衡', 2),
(43, 16, 6, '免疫调节', '特异性免疫与免疫失调', 3),
-- 思想政治
(44, 17, 7, '生活与消费', '货币、价格与消费', 1),
(45, 17, 7, '生产与消费', '生产与消费的关系、基本经济制度', 2),
(46, 18, 7, '公民的政治生活', '公民权利与义务、政治参与', 1),
(47, 18, 7, '政府与政治', '政府的职能与权力监督', 2),
(48, 19, 7, '唯物论与辩证法', '唯物主义、联系与发展', 1),
(49, 19, 7, '认识论与历史唯物主义', '实践与认识、社会历史观', 2),
-- 历史
(50, 20, 8, '先秦至秦汉', '先秦文明与秦汉大一统', 1),
(51, 20, 8, '隋唐至宋元', '制度变革与经济重心南移', 2),
(52, 20, 8, '明清', '明清政治、经济与文化', 3),
(53, 21, 8, '晚清与民国', '近代化探索与民主革命', 1),
(54, 21, 8, '中华人民共和国史', '社会主义建设与改革开放', 2),
(55, 22, 8, '古代希腊罗马', '民主政治与罗马法', 1),
(56, 22, 8, '近代西方', '人文主义、革命与改革', 2),
(57, 22, 8, '20 世纪世界', '两次世界大战与冷战', 3),
-- 地理
(58, 23, 9, '地球运动', '自转、公转及其地理意义', 1),
(59, 23, 9, '大气环境', '大气受热过程与天气系统', 2),
(60, 23, 9, '水循环与洋流', '水循环、洋流及其影响', 3),
(61, 24, 9, '人口与城市', '人口迁移与城市化', 1),
(62, 24, 9, '农业与工业区位', '区位因素与产业布局', 2),
(63, 25, 9, '中国地理概况', '中国自然与人文地理特征', 1),
(64, 25, 9, '世界地理概况', '世界主要区域地理特征', 2),
-- 信息技术
(65, 26, 10, '数据与信息', '数据、信息与知识', 1),
(66, 26, 10, '二进制与编码', '数制转换、字符编码', 2),
(67, 27, 10, '算法与流程图', '算法描述与流程图', 1),
(68, 27, 10, 'Python 程序设计', '数据类型、分支与循环', 2),
(69, 28, 10, '计算机网络', '网络协议与 IP 地址', 1),
(70, 28, 10, '信息安全与伦理', '信息安全、法律法规', 2),
-- 通用技术
(71, 29, 11, '技术及其性质', '技术的价值与性质', 1),
(72, 29, 11, '设计的一般过程', '设计过程与评价', 2),
(73, 30, 11, '结构与设计', '结构的稳定性与强度', 1),
(74, 30, 11, '流程与设计', '流程的组成与优化', 2),
(75, 31, 11, '系统与设计', '系统的特性与优化', 1),
(76, 31, 11, '控制与设计', '开环与闭环控制', 2);

-- =============================================================
-- 兼容旧库迁移：为 chapter / knowledge_point 增加 team_id 列
-- （NULL=平台公共只读；非空=所属空间私有，允许在平台学科/章节下添加本空间私有章节/知识点）
-- MySQL 8 无 ADD COLUMN IF NOT EXISTS，这里用 information_schema 判断后动态执行
-- =============================================================
SET @has_chapter_team := (SELECT COUNT(*) FROM information_schema.COLUMNS
  WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'chapter' AND COLUMN_NAME = 'team_id');
SET @sql_chapter_team := IF(@has_chapter_team = 0,
  'ALTER TABLE chapter ADD COLUMN team_id BIGINT UNSIGNED DEFAULT NULL COMMENT ''所属空间id（NULL=平台公共只读 / 非空=空间私有）'' AFTER id',
  'SELECT 1');
PREPARE stmt_chapter_team FROM @sql_chapter_team;
EXECUTE stmt_chapter_team;
DEALLOCATE PREPARE stmt_chapter_team;

SET @has_kp_team := (SELECT COUNT(*) FROM information_schema.COLUMNS
  WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'knowledge_point' AND COLUMN_NAME = 'team_id');
SET @sql_kp_team := IF(@has_kp_team = 0,
  'ALTER TABLE knowledge_point ADD COLUMN team_id BIGINT UNSIGNED DEFAULT NULL COMMENT ''所属空间id（NULL=平台公共只读 / 非空=空间私有）'' AFTER id',
  'SELECT 1');
PREPARE stmt_kp_team FROM @sql_kp_team;
EXECUTE stmt_kp_team;
DEALLOCATE PREPARE stmt_kp_team;
