package com.atharva.frontline.service;

import com.atharva.frontline.repository.CustomUsersRepository;
import com.atharva.frontline.security.AccountType;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class CustomUserDetailService implements UserDetailsService {
    private final CustomUsersRepository users;

    @Override
    public UserDetails loadUserByUsername(String username) {
        return users.findByUsername(username)
                .filter(user -> AccountType.EMPLOYEE.accepts(user.getRole()))
                .orElseThrow(() -> new UsernameNotFoundException("Account unavailable"));
    }
}
