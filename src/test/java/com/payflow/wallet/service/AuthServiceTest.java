package com.payflow.wallet.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.crypto.password.PasswordEncoder;

import com.payflow.wallet.dto.AuthResponse;
import com.payflow.wallet.dto.LoginRequest;
import com.payflow.wallet.dto.RegisterRequest;
import com.payflow.wallet.entity.User;
import com.payflow.wallet.exception.DuplicateEmailException;
import com.payflow.wallet.repository.UserRepository;
import com.payflow.wallet.security.JwtService;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    @Mock
    private JwtService jwtService;

    @Mock
    private AuthenticationManager authenticationManager;

    @InjectMocks
    private AuthService authService;

    @Test
    void registerSavesUserWithEncodedPasswordAndZeroBalanceWallet() {
        when(userRepository.existsByEmail("new@x.com")).thenReturn(false);
        when(passwordEncoder.encode("secret123")).thenReturn("hashed");
        when(jwtService.generateToken("new@x.com")).thenReturn("token-123");
        when(userRepository.save(any(User.class))).thenAnswer(invocation -> invocation.getArgument(0));

        AuthResponse response = authService.register(
                new RegisterRequest("New User", "new@x.com", "secret123"));

        ArgumentCaptor<User> captor = ArgumentCaptor.forClass(User.class);
        verify(userRepository).save(captor.capture());
        User saved = captor.getValue();
        assertEquals("hashed", saved.getPassword());
        assertEquals("ROLE_USER", saved.getRole());
        assertNotNull(saved.getWallet());
        assertEquals(BigDecimal.ZERO, saved.getWallet().getBalance());
        assertSame(saved, saved.getWallet().getUser());
        assertEquals("token-123", response.token());
        assertEquals("Bearer", response.tokenType());
    }

    @Test
    void registerRejectsDuplicateEmail() {
        when(userRepository.existsByEmail("dup@x.com")).thenReturn(true);

        assertThrows(DuplicateEmailException.class, () -> authService.register(
                new RegisterRequest("Dup User", "dup@x.com", "secret123")));

        verify(userRepository, never()).save(any());
    }

    @Test
    void loginAuthenticatesAndReturnsToken() {
        User user = new User();
        user.setName("Ayush");
        user.setEmail("a@x.com");
        user.setPassword("hashed");
        when(userRepository.findByEmail("a@x.com")).thenReturn(Optional.of(user));
        when(jwtService.generateToken("a@x.com")).thenReturn("token-xyz");

        AuthResponse response = authService.login(new LoginRequest("a@x.com", "secret123"));

        verify(authenticationManager).authenticate(
                any(UsernamePasswordAuthenticationToken.class));
        assertEquals("token-xyz", response.token());
        assertEquals("a@x.com", response.email());
    }
}
