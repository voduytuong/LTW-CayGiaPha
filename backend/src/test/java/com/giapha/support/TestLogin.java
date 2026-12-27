package com.giapha.support;

import com.giapha.common.security.AuthenticatedUser;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

/** Giả lập người đã đăng nhập trong kiểm thử: {@code get("/...").with(TestLogin.as(userId, "MEMBER"))}. */
public final class TestLogin {

    private TestLogin() {
    }

    public static RequestPostProcessor as(UUID userId, String role) {
        return SecurityMockMvcRequestPostProcessors.authentication(authentication(userId, role));
    }

    public static Authentication authentication(UUID userId, String role) {
        AuthenticatedUser user = new AuthenticatedUser(userId, UUID.randomUUID(), Set.of(role));
        return new UsernamePasswordAuthenticationToken(user, null, List.of());
    }
}
