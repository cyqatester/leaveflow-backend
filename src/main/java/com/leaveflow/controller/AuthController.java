package com.leaveflow.controller;

import com.leaveflow.dto.ApiDtos.LoginRequest;
import com.leaveflow.dto.ApiDtos.LoginResponse;
import com.leaveflow.dto.ApiDtos.ChangePasswordRequest;
import com.leaveflow.dto.ApiDtos.MessageDto;
import com.leaveflow.dto.ApiDtos.UserDto;
import com.leaveflow.service.AuthService;
import com.leaveflow.service.CurrentUserService;
import io.swagger.v3.oas.annotations.Operation;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/auth")
public class AuthController {
    private final AuthService authService;
    private final CurrentUserService currentUserService;

    public AuthController(AuthService authService, CurrentUserService currentUserService) {
        this.authService = authService;
        this.currentUserService = currentUserService;
    }

    @PostMapping("/login")
    @Operation(security = {})
    public ResponseEntity<LoginResponse> login(@Valid @RequestBody LoginRequest request) {
        return ResponseEntity.ok(authService.login(request));
    }

    @GetMapping("/me")
    public UserDto me(@AuthenticationPrincipal Jwt jwt) {
        return authService.toDto(currentUserService.fromJwt(jwt));
    }

    @PutMapping("/password")
    public MessageDto changePassword(@AuthenticationPrincipal Jwt jwt,
                                     @Valid @RequestBody ChangePasswordRequest request) {
        return authService.changePassword(currentUserService.fromJwt(jwt), request);
    }
}
