package com.giapha.modules.auth.entity;

import com.giapha.common.audit.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;

/** Một khóa cấu hình. Khóa được tạo sẵn bằng migration, ứng dụng chỉ đổi giá trị. */
@Entity
@Table(name = "system_config")
public class SystemConfig extends BaseEntity {

    @Column(name = "config_key", nullable = false, updatable = false, length = 100)
    private String configKey;

    @Column(name = "config_value", nullable = false, length = 500)
    private String configValue;

    @Column(name = "value_type", nullable = false, updatable = false, length = 20)
    private String valueType;

    @Column(name = "description", nullable = false, updatable = false)
    private String description;

    protected SystemConfig() {
    }

    public SystemConfig(String configKey, String configValue, String valueType, String description) {
        this.configKey = configKey;
        this.configValue = configValue;
        this.valueType = valueType;
        this.description = description;
    }

    public void changeValue(String value) {
        this.configValue = value;
    }

    public String getConfigKey() {
        return configKey;
    }

    public String getConfigValue() {
        return configValue;
    }

    public String getValueType() {
        return valueType;
    }

    public String getDescription() {
        return description;
    }
}
