package com.atharva.frontline.service;

import com.atharva.frontline.dto.request.LoginRequest;
import com.atharva.frontline.dto.response.AccessTokenResponse;
import com.atharva.frontline.dto.response.LoginResponseTokens;
import com.atharva.frontline.dto.response.SingleResponse;
import com.atharva.frontline.entity.RefreshToken;
import com.atharva.frontline.entity.Users;
import com.atharva.frontline.enums.RoleType;
import com.atharva.frontline.exception.AuthenticationException;
import com.atharva.frontline.repository.RefreshTokenRepository;
import com.atharva.frontline.security.AccountType;
import com.atharva.frontline.security.BearerAuthenticator;
import com.atharva.frontline.security.OpaqueToken;
import com.atharva.frontline.util.JwtUtil;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.authentication.dao.DaoAuthenticationProvider;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;

import static com.atharva.frontline.constants.AuthConstants.BAD_CREDENTIALS;
import static com.atharva.frontline.constants.AuthConstants.LOGIN_AGAIN;
import static com.atharva.frontline.constants.AuthConstants.LOGOUT_SUCCESSFUL;

@Service
public class SessionService {
    private static final long REFRESH_SECONDS = 3000;

    private final RefreshTokenRepository refreshTokens;
    private final BearerAuthenticator accounts;
    private final JwtUtil jwtUtil;
    private final DaoAuthenticationProvider customerProvider;
    private final DaoAuthenticationProvider employeeProvider;

    public SessionService(RefreshTokenRepository refreshTokens, BearerAuthenticator accounts, JwtUtil jwtUtil,
                          CustomerService customers, CustomUserDetailService employees, PasswordEncoder encoder) {
        this.refreshTokens = refreshTokens;
        this.accounts = accounts;
        this.jwtUtil = jwtUtil;
        customerProvider = new DaoAuthenticationProvider(customers);
        customerProvider.setPasswordEncoder(encoder);
        employeeProvider = new DaoAuthenticationProvider(employees);
        employeeProvider.setPasswordEncoder(encoder);
    }

    @Transactional
    public LoginResponseTokens login(LoginRequest request, AccountType type) {
        var provider = type == AccountType.CUSTOMER ? customerProvider : employeeProvider;
        UserDetails account;
        try {
            account = (UserDetails) provider.authenticate(UsernamePasswordAuthenticationToken.unauthenticated(
                    request.getUsername(), request.getPassword())).getPrincipal();
        } catch (org.springframework.security.core.AuthenticationException e) {
            throw new AuthenticationException(BAD_CREDENTIALS);
        }

        String username = account.getUsername();
        String refresh = OpaqueToken.generate();
        refreshTokens.save(RefreshToken.builder()
                .token(OpaqueToken.digest(refresh))
                .accountType(type)
                .username(username)
                .expireAt(Instant.now().plusSeconds(REFRESH_SECONDS))
                .build());
        return LoginResponseTokens.builder()
                .accessToken(jwtUtil.generateJwtToken(username, type))
                .refreshToken(refresh)
                .role(roleOf(account))
                .build();
    }

    @Transactional
    public AccessTokenResponse refresh(String token, AccountType type) {
        RefreshToken session = findSession(token, type);
        if (!session.getExpireAt().isAfter(Instant.now())) {
            throw new AuthenticationException(LOGIN_AGAIN);
        }
        UserDetails account;
        try {
            account = accounts.activeAccount(type, session.getUsername());
        } catch (org.springframework.security.core.AuthenticationException e) {
            throw new AuthenticationException(LOGIN_AGAIN);
        }

        String replacement = OpaqueToken.generate();
        session.setToken(OpaqueToken.digest(replacement));
        return new AccessTokenResponse(jwtUtil.generateJwtToken(session.getUsername(), type), replacement, roleOf(account));
    }

    @Transactional
    public SingleResponse logout(String token, AccountType type) {
        refreshTokens.delete(findSession(token, type));
        return SingleResponse.builder().message(LOGOUT_SUCCESSFUL).build();
    }

    private RefreshToken findSession(String token, AccountType type) {
        return refreshTokens.findByTokenAndAccountType(OpaqueToken.digest(token), type)
                .orElseThrow(() -> new AuthenticationException(LOGIN_AGAIN));
    }

    private RoleType roleOf(UserDetails account) {
        return account instanceof Users employee ? employee.getRole() : RoleType.CUSTOMER;
    }
}
