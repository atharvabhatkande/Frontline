package com.atharva.frontline.service;

import com.atharva.frontline.dto.request.CustomerRegisterRequest;
import com.atharva.frontline.dto.response.SingleResponse;
import com.atharva.frontline.entity.Customer;
import com.atharva.frontline.enums.RoleType;
import com.atharva.frontline.exception.AlreadyExistException;
import com.atharva.frontline.repository.CustomerRepository;
import com.atharva.frontline.security.AccountType;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import static com.atharva.frontline.constants.AuthConstants.REGISTRATION_SUCCESS;

@Service
@RequiredArgsConstructor
public class CustomerAuthService {
    private final CustomerRepository accounts;
    private final InvitationService invitations;
    private final PasswordEncoder passwordEncoder;

    @Transactional
    public SingleResponse registerCustomer(CustomerRegisterRequest request) {
        RoleType role = invitations.redeem(request.getUsername(), request.getCode(), AccountType.CUSTOMER);
        if (accounts.findByUsername(request.getUsername()).isPresent()) {
            throw new AlreadyExistException("Account already exists");
        }

        accounts.save(Customer.builder()
                .username(request.getUsername())
                .password(passwordEncoder.encode(request.getPassword()))
                .isEnabled(true)
                .role(role)
                .firstName(request.getFirstName())
                .lastName(request.getLastName())
                .phoneNumber(request.getPhoneNumber())
                .build());
        return SingleResponse.builder().message(REGISTRATION_SUCCESS).build();
    }
}
