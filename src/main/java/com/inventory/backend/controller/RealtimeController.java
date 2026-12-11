package com.inventory.backend.controller;

import com.inventory.backend.security.CustomUserDetailsService;
import com.inventory.backend.security.JwtService;
import com.inventory.backend.security.RevokedTokenService;
import com.inventory.backend.service.RealtimeEventService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

@RestController
@RequestMapping("/api/realtime")
@RequiredArgsConstructor
public class RealtimeController {

    private final RealtimeEventService realtimeEventService;
    private final JwtService jwtService;
    private final CustomUserDetailsService userDetailsService;
    private final RevokedTokenService revokedTokenService;

    @GetMapping(value = "/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter stream(
            @RequestParam(required = false) String token,
            @RequestHeader(value = "Authorization", required = false) String authHeader) {

        String jwt = token;
        if ((jwt == null || jwt.isBlank()) && authHeader != null && authHeader.startsWith("Bearer ")) {
            jwt = authHeader.substring(7);
        }

        if (jwt == null || jwt.isBlank() || revokedTokenService.isRevoked(jwt) || !jwtService.isAccessToken(jwt)) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Valid access token required for SSE stream");
        }

        try {
            String username = jwtService.extractUsername(jwt);
            UserDetails details = userDetailsService.loadUserByUsername(username);
            if (!jwtService.isTokenValid(jwt, details) || !details.isEnabled()) {
                throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid or expired token");
            }
        } catch (ResponseStatusException rse) {
            throw rse;
        } catch (Exception ex) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid token");
        }

        return realtimeEventService.subscribe();
    }
}
