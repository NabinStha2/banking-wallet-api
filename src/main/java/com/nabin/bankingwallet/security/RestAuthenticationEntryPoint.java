package com.nabin.bankingwallet.security;

import com.nabin.bankingwallet.common.exception.ApiError;
import lombok.RequiredArgsConstructor;
import tools.jackson.databind.ObjectMapper;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.MediaType;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.util.UUID;

@Component
@RequiredArgsConstructor
public class RestAuthenticationEntryPoint implements AuthenticationEntryPoint {

    private final ObjectMapper mapper;

    @Override
    public void commence(HttpServletRequest request, HttpServletResponse response,
                         AuthenticationException ex) throws IOException {
        response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        mapper.writeValue(response.getOutputStream(),
                          ApiError.of(UUID
                                              .randomUUID()
                                              .toString(), "UNAUTHORIZED",
                                      "Authentication required",
                                      HttpServletResponse.SC_UNAUTHORIZED,
                                      "UNAUTHORIZED", request.getRequestURI(),
                                      request.getMethod()));
    }
}
