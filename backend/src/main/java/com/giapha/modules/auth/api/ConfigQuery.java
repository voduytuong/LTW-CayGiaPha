package com.giapha.modules.auth.api;

/** Đọc cấu hình hệ thống. Giá trị mới có hiệu lực trong vòng 1 phút (FR-87). */
public interface ConfigQuery {

    int getInt(String key);

    String getString(String key);
}
