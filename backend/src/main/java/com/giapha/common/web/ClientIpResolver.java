package com.giapha.common.web;

import jakarta.servlet.http.HttpServletRequest;
import java.util.regex.Pattern;
import org.springframework.stereotype.Component;

/** Lấy địa chỉ IP thật của người gọi. Nginx ghi đè X-Real-IP nên người gọi không tự đặt được. */
@Component
public class ClientIpResolver {

    private static final String REAL_IP_HEADER = "X-Real-IP";
    /** Chỉ nhận ký tự có trong địa chỉ IPv4, IPv6; tối đa 45 ký tự như cột audit_log.ip_address. */
    private static final Pattern IP_ADDRESS = Pattern.compile("[0-9a-fA-F.:]{2,45}");

    public String resolve(HttpServletRequest request) {
        String realIp = request.getHeader(REAL_IP_HEADER);
        return realIp != null && IP_ADDRESS.matcher(realIp).matches() ? realIp : request.getRemoteAddr();
    }
}
