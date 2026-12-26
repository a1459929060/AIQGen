package com.aiqgen.llm.support;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * JsonRobustParser 五级容错解析单元测试（含真实故障样本）
 */
class JsonRobustParserTest {

    private final JsonRobustParser parser = new JsonRobustParser(new ObjectMapper());

    private final String sample = """
            {
              "questions": [
                {
                  "type": "single",
                  "stem": "若集合 A={1,2,3}，B={2,3,4}，则 A∩B=（ ）",
                  "options": [
                    {"key": "A", "text": "{1}"},
                    {"key": "B", "text": "{2,3}"},
                    {"key": "C", "text": "{4}"},
                    {"key": "D", "text": "{1,4}"}
                  ],
                  "answer": "B",
                  "analysis": "交集为公共元素 2、3。",
                  "knowledgePoints": ["集合的概念与运算"]
                },
                {
                  "type": "short",
                  "stem": "请简述函数单调性的定义。",
                  "answer": "若对任意 x1<x2 有 f(x1)≤f(x2)，则 f 在区间上单调递增。",
                  "analysis": "要点：任取两点比较函数值。",
                  "knowledgePoints": ["函数的单调性与最值"]
                }
              ]
            }
            """;

    @Test
    void shouldParseNormalJson() {
        ParseResult r = parser.parse(sample, 2);
        assertEquals(2, r.getSuccessCount());
        assertEquals(0, r.getFailCount());
        assertEquals("single", r.getQuestions().get(0).getType());
        assertEquals("B", r.getQuestions().get(0).getAnswer());
        assertEquals(4, r.getQuestions().get(0).getOptions().size());
        assertEquals("short", r.getQuestions().get(1).getType());
    }

    @Test
    void shouldParseLiteralNewlineJson() {
        // 真实故障样本（record 3）：模型把换行写成字面量 \n（引号为真实引号），导致整体解析失败
        String literal = "{\\n  \"questions\": [\\n    {\\n      \"type\": \"single\",\\n"
                + "      \"stem\": \"若 A={1,2}, B={2,3}，则 A∪B=（ ）\",\\n"
                + "      \"options\": [{\"key\": \"A\", \"text\": \"{1}\"}, {\"key\": \"B\", \"text\": \"{1,2,3}\"}],\\n"
                + "      \"answer\": \"B\",\\n"
                + "      \"analysis\": \"并集为 1、2、3。\"\\n"
                + "    }\\n  ]\\n}";
        ParseResult r = parser.parse(literal, 1);
        assertEquals(1, r.getSuccessCount(), "应通过反转义恢复解析，实际错误：" + r.getError());
        assertEquals("single", r.getQuestions().get(0).getType());
        assertEquals("B", r.getQuestions().get(0).getAnswer());
    }

    @Test
    void shouldParseCodeFencedJson() {
        String fenced = "```json\n" + sample + "\n```";
        ParseResult r = parser.parse(fenced, 2);
        assertEquals(2, r.getSuccessCount());
    }

    @Test
    void shouldRepairTruncatedJson() {
        // 截断：最后一个题目的 analysis 与收尾括号丢失
        String truncated = sample.substring(0, sample.length() - 30);
        ParseResult r = parser.parse(truncated, 2);
        assertTrue(r.getSuccessCount() >= 1, "应至少解析出完整的第一题");
    }

    @Test
    void shouldDecodeStringWrappedJson() {
        ObjectMapper om = new ObjectMapper();
        String wrapped;
        try {
            wrapped = om.writeValueAsString(sample); // 把整个 JSON 变成一个字符串值
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
        ParseResult r = parser.parse(wrapped, 2);
        assertEquals(2, r.getSuccessCount(), "应解码字符串包装后解析，实际错误：" + r.getError());
    }

    @Test
    void shouldDropQuestionWithEmptyAnswer() {
        String emptyAnswer = "{\"questions\":[{\"type\":\"short\",\"stem\":\"某题\",\"answer\":\"\"}]}";
        ParseResult r = parser.parse(emptyAnswer, 1);
        assertEquals(0, r.getSuccessCount(), "空答案的题目应判为无效");
    }

    @Test
    void shouldFailOnGarbage() {
        ParseResult r = parser.parse("这是一段完全无关的文本", 3);
        assertEquals(0, r.getSuccessCount());
        assertEquals(3, r.getFailCount());
    }

    @Test
    void shouldNormalizeChineseTypeNames() {
        // 真实故障样本（variant record 25）：模型把 type 输出为中文"单选题"等
        String chinese = "{\"questions\":["
                + "{\"type\":\"单选题\",\"stem\":\"下列各式中，能表示 y 是 x 的函数的是（ ）\","
                + "\"options\":[{\"key\":\"A\",\"text\":\"y²＝x\"},{\"key\":\"B\",\"text\":\"y＝2x＋1\"}],"
                + "\"answer\":\"B\",\"analysis\":\"解析\"},"
                + "{\"type\":\"多选题\",\"stem\":\"下列属于函数的有（ ）\","
                + "\"options\":[{\"key\":\"A\",\"text\":\"y=x\"},{\"key\":\"B\",\"text\":\"y=|x|\"}],"
                + "\"answer\":[\"A\",\"B\"],\"analysis\":\"解析\"},"
                + "{\"type\":\"判断题\",\"stem\":\"函数必有定义域。\",\"answer\":\"T\"},"
                + "{\"type\":\"简答题\",\"stem\":\"简述函数的概念。\",\"answer\":\"要点\"}]}";
        ParseResult r = parser.parse(chinese, 4);
        assertEquals(4, r.getSuccessCount(), "中文题型名应被归一化，实际错误：" + r.getError());
        assertEquals("single", r.getQuestions().get(0).getType());
        assertEquals("multiple", r.getQuestions().get(1).getType());
        assertEquals("judge", r.getQuestions().get(2).getType());
        assertEquals("short", r.getQuestions().get(3).getType());
    }
}
