package com.campus.lostfound.config;

import com.campus.lostfound.common.BizException;
import com.campus.lostfound.common.ErrorCode;
import com.campus.lostfound.domain.entity.User;
import com.campus.lostfound.repository.UserRepository;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

/**
 * 登录拦截器：解析 X-Token / Bearer Token，写入 {@link UserContext}。
 */
@Component
public class AuthInterceptor implements HandlerInterceptor {

    private final TokenStore tokenStore;
    private final UserRepository userRepository;

    public AuthInterceptor(TokenStore tokenStore, UserRepository userRepository) {
        this.tokenStore = tokenStore;
        this.userRepository = userRepository;
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        if ("OPTIONS".equalsIgnoreCase(request.getMethod())) {
            return true;
        }
        String token = request.getHeader("X-Token");
        if (token == null || token.isBlank()) {
            String authorization = request.getHeader("Authorization");
            if (authorization != null && authorization.startsWith("Bearer ")) {
                token = authorization.substring(7);
            }
        }

        Long userId = tokenStore.resolve(token).orElse(null);
        if (userId == null) {
            // 信息广场允许游客浏览：只读接口不强制登录，写操作仍需鉴权
            if (isPublicRead(request)) {
                return true;
            }
            throw new BizException(ErrorCode.UNAUTHORIZED, "登录状态已失效，请重新登录");
        }

        User user = userRepository.findById(userId)
                .filter(User::isEnabled)
                .orElseThrow(() -> new BizException(ErrorCode.UNAUTHORIZED, "用户不存在或已被禁用"));
        UserContext.set(new CurrentUser(user.getId(), user.getUsername(), user.getRealName(), user.getRole()));
        return true;
    }

    /**
     * 游客可读接口：列表、详情、匹配榜。
     */
    private boolean isPublicRead(HttpServletRequest request) {
        if (!"GET".equalsIgnoreCase(request.getMethod())) {
            return false;
        }
        String uri = request.getRequestURI();
        return uri.matches("^/api/items(/\\d+)?$")
                || uri.matches("^/api/items/\\d+/matches$")
                || uri.equals("/api/matches/hot");
    }

    @Override
    public void afterCompletion(HttpServletRequest request, HttpServletResponse response,
                                Object handler, Exception ex) {
        UserContext.clear();
    }
}
