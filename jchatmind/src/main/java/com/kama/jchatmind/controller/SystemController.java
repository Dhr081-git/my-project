package com.kama.jchatmind.controller;

import com.kama.jchatmind.model.common.ApiResponse;
import com.kama.jchatmind.model.response.SchemaSelfCheckResponse;
import com.kama.jchatmind.service.SchemaSelfCheckService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/system")
@RequiredArgsConstructor
public class SystemController {

    private final SchemaSelfCheckService schemaSelfCheckService;

    @GetMapping("/schema-self-check")
    public ApiResponse<SchemaSelfCheckResponse> schemaSelfCheck() {
        return ApiResponse.success(schemaSelfCheckService.check());
    }
}
