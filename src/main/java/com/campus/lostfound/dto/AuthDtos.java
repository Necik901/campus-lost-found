package com.campus.lostfound.dto;

import com.campus.lostfound.domain.entity.User;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * 用户相关请求 / 响应对象。
 */
public final class AuthDtos {

    private AuthDtos() {
    }

    public record RegisterRequest(
            @NotBlank(message = "用户名不能为空")
            @Size(min = 3, max = 20, message = "用户名长度需在 3-20 之间")
            String username,

            @NotBlank(message = "密码不能为空")
            @Size(min = 6, max = 32, message = "密码长度需在 6-32 之间")
            String password,

            @NotBlank(message = "姓名不能为空")
            String realName,

            String studentNo,

            @Pattern(regexp = "^$|^1[3-9]\\d{9}$", message = "手机号格式不正确")
            String phone) {
    }

    public record LoginRequest(
            @NotBlank(message = "用户名不能为空") String username,
            @NotBlank(message = "密码不能为空") String password) {
    }

    public record LoginResponse(String token, UserVO user) {
    }

    public record UserVO(Long id, String username, String realName, String studentNo,
                         String phone, String role, String roleLabel) {

        public static UserVO from(User user) {
            return new UserVO(user.getId(), user.getUsername(), user.getRealName(),
                    user.getStudentNo(), user.getPhone(), user.getRole().name(),
                    user.getRole().getLabel());
        }
    }
}
