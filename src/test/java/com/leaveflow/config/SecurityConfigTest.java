package com.leaveflow.config;

import com.leaveflow.domain.User;
import com.leaveflow.repository.UserRepository;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.jwt.Jwt;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class SecurityConfigTest {
    @Test
    void inactiveUserJwtDoesNotAuthenticate() {
        UserRepository userRepository = mock(UserRepository.class);
        User user = mock(User.class);
        when(userRepository.findByEmailIgnoreCase("inactive@example.com")).thenReturn(Optional.of(user));
        when(user.isActive()).thenReturn(false);
        Jwt jwt = Jwt.withTokenValue("token")
                .header("alg", "none")
                .subject("inactive@example.com")
                .claim("roles", java.util.List.of("ADMIN"))
                .build();

        var authentication = new SecurityConfig().jwtAuthenticationConverter(userRepository).convert(jwt);

        assertFalse(authentication.isAuthenticated());
    }
}
