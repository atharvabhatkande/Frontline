package com.atharva.frontline.controller;

import com.atharva.frontline.dto.request.RegisterRequest;
import com.atharva.frontline.dto.request.LoginRequest;
import com.atharva.frontline.dto.request.RefreshTokenRequest;
import com.atharva.frontline.dto.response.AccessTokenResponse;
import com.atharva.frontline.dto.response.ApplicationResponse;
import com.atharva.frontline.dto.response.LoginResponseTokens;
import com.atharva.frontline.dto.response.SingleResponse;
import com.atharva.frontline.security.AccountType;
import com.atharva.frontline.service.UserAuthService;
import com.atharva.frontline.service.SessionService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
@RequiredArgsConstructor
@RequestMapping("/auth/user")
public class UserAuthController {
    private final UserAuthService registration;
    private final SessionService sessions;

    @PostMapping("/login")
    public ApplicationResponse<LoginResponseTokens> login(@Valid @RequestBody LoginRequest request) {
        return new ApplicationResponse<>(sessions.login(request, AccountType.EMPLOYEE));
    }

    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    public ApplicationResponse<SingleResponse> register(@Valid @RequestBody RegisterRequest request) {
        return new ApplicationResponse<>(registration.registerUser(request));
    }

    @PostMapping("/refresh")
    public ApplicationResponse<AccessTokenResponse> refresh(@Valid @RequestBody RefreshTokenRequest request) {
        return new ApplicationResponse<>(sessions.refresh(request.refreshToken(), AccountType.EMPLOYEE));
    }

    @PostMapping("/logout")
    public ApplicationResponse<SingleResponse> logout(@Valid @RequestBody RefreshTokenRequest request) {
        return new ApplicationResponse<>(sessions.logout(request.refreshToken(), AccountType.EMPLOYEE));
    }
}
