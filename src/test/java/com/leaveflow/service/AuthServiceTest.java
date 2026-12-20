package com.leaveflow.service;

import com.leaveflow.domain.Role;
import com.leaveflow.domain.User;
import com.leaveflow.dto.ApiDtos.ChangePasswordRequest;
import com.leaveflow.repository.UserRepository;
import com.leaveflow.security.JwtService;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.server.ResponseStatusException;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {
    @Mock private UserRepository userRepository;
    @Mock private PasswordEncoder passwordEncoder;
    @Mock private JwtService jwtService;

    private AuthService service;

    @BeforeEach
    void setUp() {
        service = new AuthService(userRepository, passwordEncoder, jwtService);
    }

    @Test
    void employeeCanChangePasswordAfterVerifyingCurrentPassword() {
        User employee = mock(User.class);
        when(employee.getId()).thenReturn(10L);
        when(employee.getRole()).thenReturn(Role.EMPLOYEE);
        when(employee.getPasswordHash()).thenReturn("old-hash");
        when(employee.isActive()).thenReturn(true);
        when(userRepository.findById(10L)).thenReturn(Optional.of(employee));
        when(passwordEncoder.matches("OldPassword1!", "old-hash")).thenReturn(true);
        when(passwordEncoder.encode("NewPassword1!")).thenReturn("new-hash");

        var result = service.changePassword(employee,
                new ChangePasswordRequest("OldPassword1!", "NewPassword1!"));

        assertEquals("Password updated successfully.", result.message());
        verify(employee).setPasswordHash("new-hash");
    }

    @Test
    void incorrectCurrentPasswordIsRejected() {
        User manager = mock(User.class);
        when(manager.getId()).thenReturn(11L);
        when(manager.getRole()).thenReturn(Role.MANAGER);
        when(manager.getPasswordHash()).thenReturn("old-hash");
        when(manager.isActive()).thenReturn(true);
        when(userRepository.findById(11L)).thenReturn(Optional.of(manager));
        when(passwordEncoder.matches("WrongPassword1!", "old-hash")).thenReturn(false);

        ResponseStatusException exception = assertThrows(ResponseStatusException.class,
                () -> service.changePassword(manager,
                        new ChangePasswordRequest("WrongPassword1!", "NewPassword1!")));

        assertEquals(400, exception.getStatusCode().value());
    }

    @Test
    void administratorsCannotUseTheEmployeePasswordEndpoint() {
        User administrator = mock(User.class);
        when(administrator.getId()).thenReturn(12L);
        when(administrator.getRole()).thenReturn(Role.ADMIN);
        when(administrator.isActive()).thenReturn(true);
        when(userRepository.findById(12L)).thenReturn(Optional.of(administrator));

        ResponseStatusException exception = assertThrows(ResponseStatusException.class,
                () -> service.changePassword(administrator,
                        new ChangePasswordRequest("OldPassword1!", "NewPassword1!")));

        assertEquals(403, exception.getStatusCode().value());
    }
}
