package com.campus.lostfound.service;

import com.campus.lostfound.common.BizException;
import com.campus.lostfound.common.ErrorCode;
import com.campus.lostfound.config.CurrentUser;
import com.campus.lostfound.config.PasswordHasher;
import com.campus.lostfound.config.TokenStore;
import com.campus.lostfound.domain.entity.User;
import com.campus.lostfound.domain.enums.UserRole;
import com.campus.lostfound.dto.AuthDtos;
import com.campus.lostfound.repository.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

/**
 * 注册、登录、登出。
 */
@Service
public class AuthService {

    private final UserRepository userRepository;
    private final TokenStore tokenStore;

    public AuthService(UserRepository userRepository, TokenStore tokenStore) {
        this.userRepository = userRepository;
        this.tokenStore = tokenStore;
    }

    @Transactional
    public AuthDtos.UserVO register(AuthDtos.RegisterRequest request) {
        if (userRepository.existsByUsername(request.username())) {
            throw new BizException(ErrorCode.CONFLICT, "用户名已被占用");
        }
        if (StringUtils.hasText(request.studentNo()) && userRepository.existsByStudentNo(request.studentNo())) {
            throw new BizException(ErrorCode.CONFLICT, "该学号已注册");
        }
        User user = new User();
        user.setUsername(request.username());
        user.setPasswordHash(PasswordHasher.hash(request.password()));
        user.setRealName(request.realName());
        user.setStudentNo(request.studentNo());
        user.setPhone(request.phone());
        user.setRole(UserRole.STUDENT);
        return AuthDtos.UserVO.from(userRepository.save(user));
    }

    @Transactional(readOnly = true)
    public AuthDtos.LoginResponse login(AuthDtos.LoginRequest request) {
        User user = userRepository.findByUsername(request.username())
                .orElseThrow(() -> new BizException(ErrorCode.UNAUTHORIZED, "用户名或密码错误"));
        if (!user.isEnabled()) {
            throw new BizException(ErrorCode.FORBIDDEN, "账号已被禁用");
        }
        if (!PasswordHasher.matches(request.password(), user.getPasswordHash())) {
            throw new BizException(ErrorCode.UNAUTHORIZED, "用户名或密码错误");
        }
        String token = tokenStore.issue(user.getId());
        return new AuthDtos.LoginResponse(token, AuthDtos.UserVO.from(user));
    }

    public void logout(String token) {
        tokenStore.revoke(token);
    }

    @Transactional(readOnly = true)
    public AuthDtos.UserVO me(CurrentUser current) {
        return userRepository.findById(current.id())
                .map(AuthDtos.UserVO::from)
                .orElseThrow(() -> new BizException(ErrorCode.NOT_FOUND, "用户不存在"));
    }
}
