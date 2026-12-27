package com.giapha.modules.auth.dto;

import com.giapha.modules.auth.entity.SystemConfig;
import java.time.Instant;

public record ConfigResponse(String key, String value, String valueType, String description, Instant updatedAt) {

    public static ConfigResponse from(SystemConfig config) {
        return new ConfigResponse(config.getConfigKey(), config.getConfigValue(), config.getValueType(),
                config.getDescription(), config.getUpdatedAt());
    }
}
