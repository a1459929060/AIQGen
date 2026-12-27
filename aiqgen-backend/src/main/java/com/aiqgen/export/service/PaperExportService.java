package com.aiqgen.export.service;

import com.aiqgen.common.enums.ErrorCode;
import com.aiqgen.common.exception.BizException;
import com.aiqgen.paper.dto.PaperDetailVO;
import com.aiqgen.paper.dto.PaperQuestionVO;
import com.openhtmltopdf.pdfboxout.PdfRendererBuilder;
import lombok.extern.slf4j.Slf4j;
import org.apache.poi.xwpf.usermodel.ParagraphAlignment;
import org.apache.poi.xwpf.usermodel.XWPFDocument;
import org.apache.poi.xwpf.usermodel.XWPFParagraph;
import org.apache.poi.xwpf.usermodel.XWPFRun;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 试卷导出（基于试卷快照）：
 * - Word：Apache POI（.docx）；
 * - PDF：openhtmltopdf（HTML → PDF），使用系统黑体 simhei.ttf 支持中文。
 * 支持学生卷（不含答案）/ 教师卷（含答案与解析）。
 */
@Slf4j
@Service
public class PaperExportService {

    private static final String[] CN_NUM = {"一", "二", "三", "四", "五", "六"};
    private static final Map<String, String> TYPE_CN = Map.of(
            "single", "单项选择题", "multiple", "多项选择题", "judge", "判断题", "fill", "填空题", "short", "简答题");

    /** PDF 导出中文字体路径（默认 Windows 黑体；Docker/Linux 用 EXPORT_FONT_PATH 覆盖） */
    @Value("${aiqgen.export.font-path:C:/Windows/Fonts/simhei.ttf}")
    private String fontPath;

    // ==================== Word ====================

    public byte[] exportDocx(PaperDetailVO paper, boolean includeAnswer) {
        try (XWPFDocument doc = new XWPFDocument(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            addPara(doc, paper.getTitle(), 18, true, ParagraphAlignment.CENTER);
            addPara(doc, "姓名：______________    班级：______________    学号：______________", 11, false, ParagraphAlignment.CENTER);
            addPara(doc, "满分：" + strip(paper.getTotalScore()) + " 分" + (includeAnswer ? "    （教师卷 · 含参考答案与解析）" : ""),
                    11, false, ParagraphAlignment.CENTER);

            List<PaperQuestionVO> questions = paper.getQuestions();
            Map<String, List<PaperQuestionVO>> groups = groupByType(questions);
            int number = 1;
            int groupIndex = 0;
            for (Map.Entry<String, List<PaperQuestionVO>> entry : groups.entrySet()) {
                List<PaperQuestionVO> list = entry.getValue();
                BigDecimal groupScore = list.stream().map(PaperQuestionVO::getScore)
                        .reduce(BigDecimal.ZERO, BigDecimal::add);
                addPara(doc, CN_NUM[Math.min(groupIndex, CN_NUM.length - 1)] + "、"
                        + TYPE_CN.getOrDefault(entry.getKey(), entry.getKey()) + "（共 " + list.size()
                        + " 题，共 " + strip(groupScore) + " 分）", 13, true, ParagraphAlignment.LEFT);
                for (PaperQuestionVO q : list) {
                    XWPFParagraph p = doc.createParagraph();
                    XWPFRun r = p.createRun();
                    r.setText(number + ". " + q.getStem() + "（" + strip(q.getScore()) + "分）");
                    r.setFontSize(11);
                    number++;
                    if (q.getOptions() != null) {
                        for (Map<String, String> opt : q.getOptions()) {
                            XWPFParagraph op = doc.createParagraph();
                            op.setIndentationLeft(360);
                            XWPFRun or = op.createRun();
                            or.setText(opt.getOrDefault("key", "") + ". " + opt.getOrDefault("text", ""));
                            or.setFontSize(11);
                        }
                    }
                    if (includeAnswer) {
                        XWPFParagraph ap = doc.createParagraph();
                        ap.setIndentationLeft(360);
                        XWPFRun ar = ap.createRun();
                        ar.setText("【答案】" + answerText(q.getAnswer()));
                        ar.setFontSize(10);
                        ar.setColor("1F7A1F");
                        if (q.getAnalysis() != null && !q.getAnalysis().isBlank()) {
                            XWPFParagraph sp = doc.createParagraph();
                            sp.setIndentationLeft(360);
                            XWPFRun sr = sp.createRun();
                            sr.setText("【解析】" + q.getAnalysis());
                            sr.setFontSize(10);
                        }
                    } else {
                        // 留白供作答
                        doc.createParagraph();
                    }
                }
                groupIndex++;
            }
            doc.write(out);
            return out.toByteArray();
        } catch (Exception e) {
            log.error("Word 导出失败", e);
            throw new BizException(ErrorCode.SYSTEM_ERROR, "Word 导出失败：" + e.getMessage());
        }
    }

    private void addPara(XWPFDocument doc, String text, int fontSize, boolean bold, ParagraphAlignment align) {
        XWPFParagraph p = doc.createParagraph();
        p.setAlignment(align);
        XWPFRun r = p.createRun();
        r.setText(text == null ? "" : text);
        r.setFontSize(fontSize);
        r.setBold(bold);
    }

    // ==================== PDF ====================

    public byte[] exportPdf(PaperDetailVO paper, boolean includeAnswer) {
        File font = new File(fontPath);
        if (!font.exists()) {
            throw new BizException(ErrorCode.SYSTEM_ERROR, "未找到中文字体文件 " + fontPath + "，无法导出 PDF");
        }
        try {
            String html = buildHtml(paper, includeAnswer);
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            PdfRendererBuilder builder = new PdfRendererBuilder();
            builder.useFastMode();
            builder.useFont(font, "SimHei");
            builder.withHtmlContent(html, null);
            builder.toStream(out);
            builder.run();
            return out.toByteArray();
        } catch (Exception e) {
            log.error("PDF 导出失败", e);
            throw new BizException(ErrorCode.SYSTEM_ERROR, "PDF 导出失败：" + e.getMessage());
        }
    }

    private String buildHtml(PaperDetailVO paper, boolean includeAnswer) {
        StringBuilder html = new StringBuilder();
        html.append("<html xmlns=\"http://www.w3.org/1999/xhtml\"><head><style>")
                .append("body{font-family:'SimHei'; font-size:11pt; line-height:1.6;}")
                .append("h1{font-size:18pt; text-align:center; margin:6px 0;}")
                .append(".meta{text-align:center; font-size:11pt; margin:4px 0;}")
                .append(".group{font-size:13pt; font-weight:bold; margin:14px 0 6px;}")
                .append(".q{margin:10px 0 4px;}")
                .append(".opt{margin-left:18px;}")
                .append(".ans{color:#1F7A1F; margin-left:18px; font-size:10.5pt;}")
                .append(".ana{margin-left:18px; font-size:10.5pt;}")
                .append(".blank{height:34px; border-bottom:1px solid #ccc; margin:6px 18px;}")
                .append("</style></head><body>");
        html.append("<h1>").append(esc(paper.getTitle())).append("</h1>");
        html.append("<div class=\"meta\">姓名：______________&#160;&#160;班级：______________&#160;&#160;学号：______________</div>");
        html.append("<div class=\"meta\">满分：").append(strip(paper.getTotalScore())).append(" 分");
        if (includeAnswer) {
            html.append("&#160;&#160;（教师卷 · 含参考答案与解析）");
        }
        html.append("</div>");

        Map<String, List<PaperQuestionVO>> groups = groupByType(paper.getQuestions());
        int number = 1;
        int groupIndex = 0;
        for (Map.Entry<String, List<PaperQuestionVO>> entry : groups.entrySet()) {
            List<PaperQuestionVO> list = entry.getValue();
            BigDecimal groupScore = list.stream().map(PaperQuestionVO::getScore)
                    .reduce(BigDecimal.ZERO, BigDecimal::add);
            html.append("<div class=\"group\">").append(CN_NUM[Math.min(groupIndex, CN_NUM.length - 1)])
                    .append("、").append(esc(TYPE_CN.getOrDefault(entry.getKey(), entry.getKey())))
                    .append("（共 ").append(list.size()).append(" 题，共 ").append(strip(groupScore)).append(" 分）</div>");
            for (PaperQuestionVO q : list) {
                html.append("<div class=\"q\">").append(number).append(". ").append(esc(q.getStem()))
                        .append("（").append(strip(q.getScore())).append("分）</div>");
                number++;
                if (q.getOptions() != null) {
                    for (Map<String, String> opt : q.getOptions()) {
                        html.append("<div class=\"opt\">").append(esc(opt.getOrDefault("key", ""))).append(". ")
                                .append(esc(opt.getOrDefault("text", ""))).append("</div>");
                    }
                }
                if (includeAnswer) {
                    html.append("<div class=\"ans\">【答案】").append(esc(answerText(q.getAnswer()))).append("</div>");
                    if (q.getAnalysis() != null && !q.getAnalysis().isBlank()) {
                        html.append("<div class=\"ana\">【解析】").append(esc(q.getAnalysis())).append("</div>");
                    }
                } else {
                    html.append("<div class=\"blank\"></div>");
                }
            }
            groupIndex++;
        }
        html.append("</body></html>");
        return html.toString();
    }

    // ==================== 公共 ====================

    private Map<String, List<PaperQuestionVO>> groupByType(List<PaperQuestionVO> questions) {
        Map<String, List<PaperQuestionVO>> groups = new LinkedHashMap<>();
        for (PaperQuestionVO q : questions) {
            groups.computeIfAbsent(q.getType(), k -> new ArrayList<>()).add(q);
        }
        return groups;
    }

    private String answerText(Object answer) {
        if (answer == null) {
            return "";
        }
        if (answer instanceof List<?> list) {
            return list.stream().map(String::valueOf).collect(java.util.stream.Collectors.joining("、"));
        }
        return String.valueOf(answer);
    }

    private String strip(BigDecimal score) {
        if (score == null) {
            return "0";
        }
        return score.stripTrailingZeros().toPlainString();
    }

    private String esc(String text) {
        if (text == null) {
            return "";
        }
        return text.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
                .replace("\"", "&quot;").replace("\n", "<br/>");
    }
}
