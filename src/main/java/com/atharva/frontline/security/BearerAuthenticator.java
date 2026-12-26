package com.atharva.frontline.security;

import com.atharva.frontline.service.CustomUserDetailService;
import com.atharva.frontline.service.CustomerService;
import com.atharva.frontline.util.JwtUtil;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import lombok.RequiredArgsConstructor;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.authentication.AccountStatusUserDetailsChecker;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class BearerAuthenticator {
    private final JwtUtil jwtUtil;
    private final CustomerService customers;
    private final CustomUserDetailService employees;
    private final AccountStatusUserDetailsChecker accountStatus = new AccountStatusUserDetailsChecker();

    public Authentication authenticate(String header) {
        if (header == null || !header.startsWith("Bearer ")) {
            throw new BadCredentialsException("Bearer token required");
        }
        AccountType type;
        Claims claims;
        try {
            claims = jwtUtil.extractClaims(header.substring(7));
            String accountType = claims.get("role-type", String.class);
            if (accountType == null || claims.getSubject() == null || claims.getSubject().isBlank()
                    || claims.getExpiration() == null) {
                throw new BadCredentialsException("Invalid bearer token");
            }
            type = AccountType.valueOf(accountType);
        } catch (JwtException | IllegalArgumentException e) {
            throw new BadCredentialsException("Invalid bearer token");
        }

        UserDetails account = activeAccount(type, claims.getSubject());
        return UsernamePasswordAuthenticationToken.authenticated(account, null, account.getAuthorities());
    }

    public UserDetails activeAccount(AccountType type, String username) {
        UserDetails account = type == AccountType.CUSTOMER
                ? customers.loadUserByUsername(username)
                : employees.loadUserByUsername(username);
        accountStatus.check(account);
        return account;
    }
}
