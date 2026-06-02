package com.kama.jchatmind.model.request;

import jakarta.validation.constraints.Pattern;
import lombok.Data;

@Data
public class GenerateMeetingSummaryRequest {
    private Boolean forceRegenerate;

    @Pattern(regexp = "^[a-z]{2}(?:-[A-Z]{2})?$", message = "language 格式应为 zh-CN 或 en")
    private String language;
}
