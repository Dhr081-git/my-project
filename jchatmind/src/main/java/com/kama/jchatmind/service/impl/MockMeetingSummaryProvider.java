package com.kama.jchatmind.service.impl;

import com.kama.jchatmind.service.MeetingSummaryProvider;
import org.springframework.stereotype.Component;

@Component
public class MockMeetingSummaryProvider implements MeetingSummaryProvider {

    @Override
    public String generateSummary(String title, String transcriptText, String language) {
        return "# " + title + "\n\n"
                + "## 会议摘要\n"
                + "本次会议围绕核心任务推进情况进行了同步。\n\n"
                + "## 关键结论\n"
                + "1. 当前版本按计划推进。\n"
                + "2. 需要补充联调与回归验证。\n\n"
                + "## 行动项\n"
                + "- [待补充负责人] 完成接口联调（截止时间：待补充）\n"
                + "- [待补充负责人] 输出测试报告（截止时间：待补充）";
    }
}
