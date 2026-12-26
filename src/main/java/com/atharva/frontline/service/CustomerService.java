package com.atharva.frontline.service;

import com.atharva.frontline.repository.CustomerRepository;
import com.atharva.frontline.security.AccountType;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class CustomerService implements UserDetailsService {
    private final CustomerRepository customers;

    @Override
    public UserDetails loadUserByUsername(String username) {
        return customers.findByUsername(username)
                .filter(customer -> AccountType.CUSTOMER.accepts(customer.getRole()))
                .orElseThrow(() -> new UsernameNotFoundException("Account unavailable"));
    }
}
