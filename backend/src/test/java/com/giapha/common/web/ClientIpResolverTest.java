package com.giapha.common.web;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.mock.web.MockHttpServletRequest;

class ClientIpResolverTest {

    private final ClientIpResolver resolver = new ClientIpResolver();

    @ParameterizedTest
    @ValueSource(strings = {"203.0.113.7", "2001:db8::ff00:42:8329"})
    void usesAddressSetByNginx(String realIp) {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setRemoteAddr("172.18.0.4");
        request.addHeader("X-Real-IP", realIp);

        assertThat(resolver.resolve(request)).isEqualTo(realIp);
    }

    @Test
    void fallsBackToConnectionAddressWithoutHeader() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setRemoteAddr("127.0.0.1");

        assertThat(resolver.resolve(request)).isEqualTo("127.0.0.1");
    }

    @Test
    void ignoresHeaderThatIsNotAnIpAddress() {
        // Cột audit_log.ip_address chỉ có 45 ký tự: giá trị lạ không được làm hỏng việc ghi nhật ký.
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setRemoteAddr("127.0.0.1");
        request.addHeader("X-Real-IP", "x".repeat(300));

        assertThat(resolver.resolve(request)).isEqualTo("127.0.0.1");
    }
}
