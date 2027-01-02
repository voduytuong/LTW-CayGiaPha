package com.giapha.common.config;

import com.giapha.common.security.JwtAuthenticationFilter;
import com.giapha.common.security.JwtService;
import com.giapha.common.security.RateLimitFilter;
import com.giapha.common.security.RateLimiter;
import com.giapha.common.security.SecurityErrorHandler;
import com.giapha.common.web.ClientIpResolver;
import com.giapha.modules.auth.api.UserQuery;
import java.time.Clock;
import java.time.Duration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;

/**
 * Mọi đường dẫn đều cần đăng nhập bằng access token, trừ danh sách công khai dưới đây (SRS 5.7).
 */
@Configuration
public class SecurityConfig {

    /** Chỉ mở đúng phương thức POST: GET /api/v1/users vẫn cần đăng nhập. */
    private static final String[] PUBLIC_POST_PATHS = {
            "/api/v1/users",
            "/api/v1/auth/login",
            "/api/v1/auth/refresh",
            "/api/v1/auth/password-resets"
    };
    private static final String[] PUBLIC_PATHS = {"/actuator/health", "/swagger/**"};
    /** Cho mỗi địa chỉ IP. Cả nhà dùng chung một mạng nên không đặt thấp hơn (SRS-03). */
    private static final int REFRESHES_PER_MINUTE = 30;

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http, SecurityErrorHandler errorHandler,
                                                   JwtService jwtService, UserQuery userQuery,
                                                   ClientIpResolver ipResolver, Clock clock) throws Exception {
        RateLimiter refreshLimiter = new RateLimiter(REFRESHES_PER_MINUTE, Duration.ofMinutes(1), clock);
        return http
                // Dùng Bearer token, không dùng cookie nên không cần CSRF và phiên phía máy chủ.
                .csrf(AbstractHttpConfigurer::disable)
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .formLogin(AbstractHttpConfigurer::disable)
                .httpBasic(AbstractHttpConfigurer::disable)
                .logout(AbstractHttpConfigurer::disable)
                .authorizeHttpRequests(requests -> requests
                        .requestMatchers(HttpMethod.POST, PUBLIC_POST_PATHS).permitAll()
                        // Luồng SSE xác thực bằng vé JWT ngắn hạn (?ticket=...) trong NotificationStreamController (FR-73, NFR-23).
                        .requestMatchers(HttpMethod.GET, "/api/v1/notifications/stream").permitAll()
                        .requestMatchers(PUBLIC_PATHS).permitAll()
                        .anyRequest().authenticated())
                .addFilterBefore(new RateLimitFilter(refreshLimiter, ipResolver, errorHandler),
                        UsernamePasswordAuthenticationFilter.class)
                .addFilterBefore(new JwtAuthenticationFilter(jwtService, userQuery),
                        UsernamePasswordAuthenticationFilter.class)
                .exceptionHandling(errors -> errors
                        .authenticationEntryPoint(errorHandler)
                        .accessDeniedHandler(errorHandler))
                .build();
    }

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }
}
