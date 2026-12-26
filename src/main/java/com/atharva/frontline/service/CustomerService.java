package com.atharva.frontline.service;

import com.atharva.frontline.exception.NotFoundException;
import com.atharva.frontline.repository.CustomerRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.stereotype.Service;

import static com.atharva.frontline.constants.AuthConstants.USER;
import static com.atharva.frontline.constants.ExceptionConstants.NOT_FOUND;

@Service
@RequiredArgsConstructor
public class CustomerService implements UserDetailsService {
    private final CustomerRepository customerRepository;
    @Override
    public UserDetails loadUserByUsername(String username) {
       return customerRepository.findByUsername(username)
               .orElseThrow(()->new NotFoundException(USER+NOT_FOUND));
    }
}
