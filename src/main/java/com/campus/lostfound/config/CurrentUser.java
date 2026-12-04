package com.campus.lostfound.config;

import com.campus.lostfound.domain.enums.UserRole;

/**
 * 当前登录用户（请求级上下文）。
 */
public record CurrentUser(Long id, String username, String realName, UserRole role) {

    public boolean isAdmin() {
        return role == UserRole.ADMIN;
    }

    public boolean owns(Long ownerId) {
        return ownerId != null && ownerId.equals(id);
    }
}
