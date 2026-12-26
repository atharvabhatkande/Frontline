package com.atharva.frontline.service;

import com.atharva.frontline.dto.request.CustomerRegisterRequest;
import com.atharva.frontline.dto.request.LoginRequest;
import com.atharva.frontline.dto.request.RegisterRequest;
import com.atharva.frontline.dto.response.AccessTokenResponse;
import com.atharva.frontline.dto.response.LoginResponseTokens;
import com.atharva.frontline.dto.response.SingleResponse;
import com.atharva.frontline.entity.Customer;
import com.atharva.frontline.entity.Invitation;
import com.atharva.frontline.entity.RefreshToken;
import com.atharva.frontline.entity.Users;
import com.atharva.frontline.exception.AlreadyExistException;
import com.atharva.frontline.exception.AuthenticationException;
import com.atharva.frontline.exception.NotFoundException;
import com.atharva.frontline.repository.CustomerRepository;
import com.atharva.frontline.repository.InvitationRepository;
import com.atharva.frontline.repository.RefreshTokenRepository;
import com.atharva.frontline.util.JwtUtil;
import jakarta.transaction.Transactional;
import lombok.RequiredArgsConstructor;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.Objects;

import static com.atharva.frontline.constants.AuthConstants.*;
import static com.atharva.frontline.constants.AuthConstants.EMPLOYEE;
import static com.atharva.frontline.constants.AuthConstants.LOGIN_AGAIN;
import static com.atharva.frontline.constants.AuthConstants.LOGOUT_SUCCESSFUL;
import static com.atharva.frontline.constants.AuthConstants.REGISTRATION_SUCCESS;
import static com.atharva.frontline.constants.AuthConstants.VERIFY_CODE;
import static com.atharva.frontline.constants.ExceptionConstants.EXIST;
import static com.atharva.frontline.constants.ExceptionConstants.NOT_FOUND;

@Service
@RequiredArgsConstructor
public class CustomerAuthService {
    private final CustomerRepository customerRepository;
    private final AuthenticationManager userAuthenticationManager;
    private final JwtUtil jwtUtil;
    private final RefreshTokenRepository refreshTokenRepository;
    private final InvitationRepository invitationRepository;
    private final PasswordEncoder passwordEncoder;

    @Transactional
    public LoginResponseTokens loginCustomer(LoginRequest request) {
        try{
            Authentication authentication=userAuthenticationManager
                    .authenticate(new UsernamePasswordAuthenticationToken(request.getUsername(),request.getPassword()));

            Customer customer=(Customer) authentication.getPrincipal();
            if (Objects.isNull(customer)) {
                throw new AuthenticationException(USER+NOT_FOUND);
            }

            LoginResponseTokens loginResponseTokens= jwtUtil.generateTokens(customer,"customer",customer.getRole());
            RefreshToken refreshToken=RefreshToken.builder()
                    .token(loginResponseTokens.getRefreshToken())
                    .username(customer.getUsername())
                    .expireAt(Instant.now().plusSeconds(3000))
                    .build();

            refreshTokenRepository.save(refreshToken);
            return loginResponseTokens;

        }catch (Exception e){
            throw new AuthenticationException(BAD_CREDENTIALS);
        }

    }
    @Transactional

    public SingleResponse registerCustomer(CustomerRegisterRequest registerRequest) {

        Customer customer=customerRepository.findByUsername(registerRequest.getUsername())
                .orElse(null);
        if(!Objects.isNull(customer)){
            throw new AlreadyExistException(USER+EXIST);
        }
        Invitation invitation=invitationRepository.findByUsernameAndCode(registerRequest.getUsername(), registerRequest.getCode())
                .orElseThrow(()->new AuthenticationException(VERIFY_CODE));

        if(!Objects.equals(invitation.getCode(),registerRequest.getCode())){
            throw new AuthenticationException(VERIFY_CODE);
        }
        if(invitation.getExpireAt().isBefore(Instant.now())){
            throw new AuthenticationException(VERIFY_CODE);
        }

        Customer newCustomer=Customer.builder()
                .username(registerRequest.getUsername())
                .password(passwordEncoder.encode(registerRequest.getPassword()))
                .isEnabled(true)
                .role(invitation.getRole())
                .firstName(registerRequest.getFirstName())
                .lastName(registerRequest.getLastName())
                .phoneNumber(registerRequest.getPhoneNumber())
                .build();
        customerRepository.save(newCustomer);

        return SingleResponse.builder()
                .message(REGISTRATION_SUCCESS)
                .build();

    }

    public AccessTokenResponse generateAccessToken(String token, Users user) {
        RefreshToken refreshToken=refreshTokenRepository.findByUsernameAndToken(user.getUsername(),token)
                .orElseThrow(()-> new NotFoundException(LOGIN_AGAIN));

        if(!Objects.equals(token,refreshToken.getToken())){
            throw new AuthenticationException(LOGIN_AGAIN);
        }
        if(refreshToken.getExpireAt().isBefore(Instant.now())){
            throw new AuthenticationException(LOGIN_AGAIN);
        }

        String accessToken=jwtUtil.generateJwtToken(user.getUsername(),EMPLOYEE,user.getRole());

        return AccessTokenResponse.builder()
                .accessToken(accessToken)
                .build();
    }

    public SingleResponse logoutUser(Users user, String token) {
        RefreshToken refreshToken=refreshTokenRepository.findByUsernameAndToken(user.getUsername(),token)
                .orElseThrow(()-> new NotFoundException(LOGIN_AGAIN));

        refreshToken.setToken(null);
        refreshTokenRepository.save(refreshToken);

        return SingleResponse.builder()
                .message(LOGOUT_SUCCESSFUL)
                .build();

    }
}
