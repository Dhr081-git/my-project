package com.kama.jchatmind.model.request;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import lombok.Data;

import java.util.List;

@Data
public class SendMeetingEmailRequest {
    @NotEmpty
    private List<@Email String> recipients;

    private List<@Email String> cc;

    @NotBlank
    private String subject;

    private String content;
}
