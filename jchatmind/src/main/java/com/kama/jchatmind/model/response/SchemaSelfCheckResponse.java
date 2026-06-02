package com.kama.jchatmind.model.response;

import lombok.Builder;
import lombok.Data;

import java.util.List;

@Data
@Builder
public class SchemaSelfCheckResponse {
    private boolean ready;
    private List<String> missingTables;
    private List<String> missingColumns;
}
