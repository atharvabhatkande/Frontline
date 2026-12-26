package com.atharva.frontline.controller;

import com.atharva.frontline.dto.response.AgentResponse;
import com.atharva.frontline.dto.response.ApplicationResponse;
import com.atharva.frontline.dto.response.PageResponse;
import com.atharva.frontline.dto.response.StaffAccountResponse;
import com.atharva.frontline.entity.Users;
import com.atharva.frontline.service.UserService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
@RequestMapping("/user")
@SecurityRequirement(name = "bearerAuth")
public class UserController {
    private final UserService userService;

    @GetMapping("/staff")
    @Operation(summary = "View staff roles and account status as a super admin")
    public ApplicationResponse<PageResponse<StaffAccountResponse>> staff(@AuthenticationPrincipal Users actor,
            @RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "15") int size) {
        return new ApplicationResponse<>(userService.getStaff(actor, page, size));
    }

    @GetMapping("/agents")
    @Operation(summary = "List active agents and their current tickets as a manager")
    public ResponseEntity<ApplicationResponse<PageResponse<AgentResponse>>>getAllAgents(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "5") int size,
            @RequestParam(defaultValue = "id") String name,
            @RequestParam(defaultValue = "desc") String sortDirection
    ){
        ApplicationResponse<PageResponse<AgentResponse>>applicationResponse=new ApplicationResponse<>(userService.getAllAgents(page,size,name,sortDirection));
        return ResponseEntity.status(HttpStatus.OK).body(applicationResponse);
    }
}
