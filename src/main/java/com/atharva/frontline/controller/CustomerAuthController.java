package com.atharva.frontline.controller;

import com.atharva.frontline.dto.request.CustomerRegisterRequest;
import com.atharva.frontline.dto.request.LoginRequest;
import com.atharva.frontline.dto.request.RefreshTokenRequest;
import com.atharva.frontline.dto.response.AccessTokenResponse;
import com.atharva.frontline.dto.response.ApplicationResponse;
import com.atharva.frontline.dto.response.LoginResponseTokens;
import com.atharva.frontline.dto.response.SingleResponse;
import com.atharva.frontline.security.AccountType;
import com.atharva.frontline.service.CustomerAuthService;
import com.atharva.frontline.service.SessionService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
@RequiredArgsConstructor
@RequestMapping("/auth/customer")
public class CustomerAuthController {
    private final CustomerAuthService registration;
    private final SessionService sessions;

    @PostMapping("/login")
    public ApplicationResponse<LoginResponseTokens> login(@Valid @RequestBody LoginRequest request) {
        return new ApplicationResponse<>(sessions.login(request, AccountType.CUSTOMER));
    }

    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    public ApplicationResponse<SingleResponse> register(@Valid @RequestBody CustomerRegisterRequest request) {
        return new ApplicationResponse<>(registration.registerCustomer(request));
    }

    @PostMapping("/refresh")
    public ApplicationResponse<AccessTokenResponse> refresh(@Valid @RequestBody RefreshTokenRequest request) {
        return new ApplicationResponse<>(sessions.refresh(request.refreshToken(), AccountType.CUSTOMER));
    }

    @PostMapping("/logout")
    public ApplicationResponse<SingleResponse> logout(@Valid @RequestBody RefreshTokenRequest request) {
        return new ApplicationResponse<>(sessions.logout(request.refreshToken(), AccountType.CUSTOMER));
    }
}
