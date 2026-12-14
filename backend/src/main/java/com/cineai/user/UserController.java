package com.cineai.user;

import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.cineai.user.dto.UserResponse;

@RestController
@RequestMapping("/api/v1/users")
public class UserController {

    private final AuthService authService;

    public UserController(AuthService authService) {
        this.authService = authService;
    }

    /** Thông tin user đang đăng nhập (lấy email từ JWT). */
    @GetMapping("/me")
    public UserResponse me(Authentication authentication) {
        return authService.getProfile(authentication.getName());
    }
}
