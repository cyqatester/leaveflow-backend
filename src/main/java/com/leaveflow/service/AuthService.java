package com.leaveflow.service;

import com.leaveflow.domain.User;
import com.leaveflow.domain.Role;
import com.leaveflow.dto.ApiDtos.ChangePasswordRequest;
import com.leaveflow.dto.ApiDtos.LoginRequest;
import com.leaveflow.dto.ApiDtos.LoginResponse;
import com.leaveflow.dto.ApiDtos.MessageDto;
import com.leaveflow.dto.ApiDtos.UserDto;
import com.leaveflow.repository.UserRepository;
import com.leaveflow.security.JwtService;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class AuthService {
    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;

    public AuthService(UserRepository userRepository, PasswordEncoder passwordEncoder, JwtService jwtService) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
    }

    @Transactional(readOnly = true)
    public LoginResponse login(LoginRequest request) {
        User user = userRepository.findByEmailIgnoreCase(request.email())
                .filter(User::isActive)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid email or password."));
        if (!passwordEncoder.matches(request.password(), user.getPasswordHash())) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid email or password.");
        }
        return new LoginResponse(jwtService.createToken(user), "Bearer", toDto(user));
    }

    @Transactional
    public MessageDto changePassword(User user, ChangePasswordRequest request) {
        User managedUser = userRepository.findById(user.getId())
                .filter(User::isActive)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED,
                        "Account is inactive or no longer exists."));
        if (managedUser.getRole() != Role.EMPLOYEE && managedUser.getRole() != Role.MANAGER) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                    "Only employees and managers can change their password here.");
        }
        if (!passwordEncoder.matches(request.currentPassword(), managedUser.getPasswordHash())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Current password is incorrect.");
        }
        managedUser.setPasswordHash(passwordEncoder.encode(request.newPassword()));
        return new MessageDto("Password updated successfully.");
    }

    public UserDto toDto(User user) {
        return new UserDto(user.getId(), user.getFirstName(), user.getLastName(), user.getFullName(),
                user.getEmail(), user.getRole().name(), user.getDepartment(),
                user.getManager() == null ? null : user.getManager().getId());
    }
}
