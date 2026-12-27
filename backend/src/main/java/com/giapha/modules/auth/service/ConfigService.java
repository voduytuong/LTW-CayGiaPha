package com.giapha.modules.auth.service;

import com.giapha.common.audit.AuditAction;
import com.giapha.common.audit.AuditLogger;
import com.giapha.common.exception.ApiException;
import com.giapha.common.exception.ErrorCode;
import com.giapha.common.security.PermissionGuard;
import com.giapha.modules.auth.api.ConfigQuery;
import com.giapha.modules.auth.dto.ConfigResponse;
import com.giapha.modules.auth.dto.ConfigUpdateRequest;
import com.giapha.modules.auth.entity.SystemConfig;
import com.giapha.modules.auth.repository.SystemConfigRepository;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Xem và đổi cấu hình hệ thống (FR-87). Module khác đọc qua {@link ConfigQuery}. */
@Service
public class ConfigService implements ConfigQuery {

    private static final Duration CACHE_TTL = Duration.ofMinutes(1);

    private final SystemConfigRepository configRepository;
    private final PermissionGuard permissionGuard;
    private final AuditLogger auditLogger;
    private final Clock clock;
    private volatile CachedValues cache;

    public ConfigService(SystemConfigRepository configRepository, PermissionGuard permissionGuard,
                         AuditLogger auditLogger, Clock clock) {
        this.configRepository = configRepository;
        this.permissionGuard = permissionGuard;
        this.auditLogger = auditLogger;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public List<ConfigResponse> list() {
        permissionGuard.requireSystemAdmin();
        return configRepository.findAllActive().stream().map(ConfigResponse::from).toList();
    }

    /** Một khóa sai thì không khóa nào được lưu. */
    @Transactional
    public List<ConfigResponse> update(ConfigUpdateRequest request) {
        permissionGuard.requireSystemAdmin();
        Map<String, SystemConfig> configs = configRepository.findAllActive().stream()
                .collect(Collectors.toMap(SystemConfig::getConfigKey, Function.identity(),
                        (first, second) -> first, LinkedHashMap::new));
        rejectInvalidItems(request, configs);

        for (ConfigUpdateRequest.Item item : request.items()) {
            SystemConfig config = configs.get(item.key());
            String oldValue = config.getConfigValue();
            String newValue = item.value().strip();
            if (newValue.equals(oldValue)) {
                continue;
            }
            config.changeValue(newValue);
            auditLogger.log(AuditAction.CONFIG_CHANGED, "SYSTEM_CONFIG", config.getId(), null,
                    Map.of("key", item.key(), "oldValue", oldValue, "newValue", newValue));
        }
        // Ghi xuống ngay để updatedAt trong phản hồi là giá trị mới.
        configRepository.flush();
        return configs.values().stream().map(ConfigResponse::from).toList();
    }

    @Override
    public int getInt(String key) {
        return Integer.parseInt(getString(key));
    }

    @Override
    public String getString(String key) {
        String value = currentValues().get(key);
        if (value == null) {
            throw new IllegalArgumentException("Không có khóa cấu hình " + key);
        }
        return value;
    }

    private static void rejectInvalidItems(ConfigUpdateRequest request, Map<String, SystemConfig> configs) {
        Map<String, String> errors = new LinkedHashMap<>();
        for (ConfigUpdateRequest.Item item : request.items()) {
            String error = configs.containsKey(item.key())
                    ? ConfigRules.check(item.key(), item.value().strip())
                    : "Khóa cấu hình không tồn tại";
            if (error != null) {
                errors.put(item.key(), error);
            }
        }
        if (!errors.isEmpty()) {
            throw new ApiException(ErrorCode.VALID_001, ErrorCode.VALID_001.defaultMessage(), errors);
        }
    }

    private Map<String, String> currentValues() {
        CachedValues current = cache;
        Instant now = clock.instant();
        if (current == null || !now.isBefore(current.expiresAt())) {
            Map<String, String> values = configRepository.findAllActive().stream()
                    .collect(Collectors.toMap(SystemConfig::getConfigKey, SystemConfig::getConfigValue));
            current = new CachedValues(values, now.plus(CACHE_TTL));
            cache = current;
        }
        return current.values();
    }

    private record CachedValues(Map<String, String> values, Instant expiresAt) {
    }
}
