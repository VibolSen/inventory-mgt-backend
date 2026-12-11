package com.inventory.backend.controller;

import com.inventory.backend.dto.*;
import com.inventory.backend.exception.InvalidOperationException;
import com.inventory.backend.model.User;
import com.inventory.backend.model.enums.UserStatus;
import com.inventory.backend.repository.UserRepository;
import com.inventory.backend.security.CustomUserDetails;
import com.inventory.backend.security.JwtService;
import com.inventory.backend.security.LoginRateLimiter;
import com.inventory.backend.security.RevokedTokenService;
import com.inventory.backend.service.UserService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class AuthController {

    private final AuthenticationManager authenticationManager;
    private final JwtService jwtService;
    private final UserRepository userRepository;
    private final UserService userService;
    private final RevokedTokenService revokedTokenService;
    private final LoginRateLimiter loginRateLimiter;

    @PostMapping("/login")
    public ResponseEntity<ApiResponse<AuthResponse>> login(
            @Valid @RequestBody LoginRequest request,
            HttpServletRequest httpRequest) {
        String usernameKey = request.getUsername().trim().toLowerCase();
        String rateKey = usernameKey + "|" + (httpRequest != null ? httpRequest.getRemoteAddr() : "local");

        if (loginRateLimiter.isBlocked(rateKey)) {
            return ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS)
                    .body(ApiResponse.error("Too many failed login attempts. Please try again in 5 minutes."));
        }

        Authentication authentication;
        try {
            authentication = authenticationManager.authenticate(
                    new UsernamePasswordAuthenticationToken(usernameKey, request.getPassword()));
            loginRateLimiter.clear(rateKey);
        } catch (AuthenticationException ex) {
            loginRateLimiter.recordFailure(rateKey);
            throw ex;
        }

        CustomUserDetails principal = (CustomUserDetails) authentication.getPrincipal();
        User user = principal.getUser();

        String accessToken = jwtService.generateAccessToken(user);
        String refreshToken = jwtService.generateRefreshToken(user);

        AuthResponse authResponse = AuthResponse.builder()
                .accessToken(accessToken)
                .refreshToken(refreshToken)
                .tokenType("Bearer")
                .expiresInMs(jwtService.getJwtExpirationMs())
                .user(userService.toDTO(user))
                .build();

        return ResponseEntity.ok(ApiResponse.ok("Login successful", authResponse));
    }

    @PostMapping("/refresh")
    public ResponseEntity<ApiResponse<AuthResponse>> refresh(@Valid @RequestBody RefreshTokenRequest request) {
        String token = request.getRefreshToken();
        if (revokedTokenService.isRevoked(token)) {
            throw new InvalidOperationException("Refresh token has been revoked. Please log in again.");
        }
        if (!jwtService.isRefreshToken(token)) {
            throw new InvalidOperationException("Provided token is not a valid refresh token.");
        }

        String username = jwtService.extractUsername(token);
        User user = userRepository.findByUsername(username)
                .orElseThrow(() -> new InvalidOperationException("User associated with token not found."));

        if (user.getStatus() != UserStatus.ACTIVE) {
            throw new InvalidOperationException("User account is not active.");
        }

        CustomUserDetails userDetails = new CustomUserDetails(user);
        if (!jwtService.isTokenValid(token, userDetails)) {
            throw new InvalidOperationException("Refresh token is expired or invalid.");
        }

        // Rotate: revoke old refresh token
        revokedTokenService.revoke(token, 7L * 24 * 60 * 60 * 1000);

        String newAccessToken = jwtService.generateAccessToken(user);
        String newRefreshToken = jwtService.generateRefreshToken(user);

        AuthResponse authResponse = AuthResponse.builder()
                .accessToken(newAccessToken)
                .refreshToken(newRefreshToken)
                .tokenType("Bearer")
                .expiresInMs(jwtService.getJwtExpirationMs())
                .user(userService.toDTO(user))
                .build();

        return ResponseEntity.ok(ApiResponse.ok("Token refreshed", authResponse));
    }

    @PostMapping("/logout")
    public ResponseEntity<ApiResponse<Void>> logout(
            @RequestHeader(value = "Authorization", required = false) String authHeader,
            @RequestBody(required = false) Map<String, String> body) {
        if (authHeader != null && authHeader.startsWith("Bearer ")) {
            revokedTokenService.revoke(authHeader.substring(7), jwtService.getJwtExpirationMs());
        }
        if (body != null && body.get("refreshToken") != null) {
            revokedTokenService.revoke(body.get("refreshToken"), 7L * 24 * 60 * 60 * 1000);
        }
        return ResponseEntity.ok(ApiResponse.ok("Logged out successfully", null));
    }

    @GetMapping("/me")
    public ResponseEntity<ApiResponse<UserDTO>> getCurrentUser(@AuthenticationPrincipal CustomUserDetails principal) {
        if (principal == null) {
            throw new InvalidOperationException("No authenticated user found.");
        }
        return ResponseEntity.ok(ApiResponse.ok(userService.toDTO(principal.getUser())));
    }
}
