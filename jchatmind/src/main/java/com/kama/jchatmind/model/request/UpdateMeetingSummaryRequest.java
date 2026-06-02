package com.kama.jchatmind.model.request;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@Data
public class UpdateMeetingSummaryRequest {
    @NotBlank
    private String title;

    @NotBlank
    private String content;
}
