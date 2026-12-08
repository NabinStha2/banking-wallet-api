package com.nabin.bankingwallet.security;

import com.nabin.bankingwallet.common.exception.ApiError;
import lombok.RequiredArgsConstructor;
import tools.jackson.databind.ObjectMapper;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.MediaType;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.web.access.AccessDeniedHandler;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.util.UUID;

@Component
@RequiredArgsConstructor
public class RestAccessDeniedHandler implements AccessDeniedHandler {

    private final ObjectMapper mapper;

    @Override
    public void handle(HttpServletRequest request, HttpServletResponse response,
                       AccessDeniedException ex) throws IOException {
        response.setStatus(HttpServletResponse.SC_FORBIDDEN);
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        mapper.writeValue(response.getOutputStream(),
                          ApiError.of(UUID
                                              .randomUUID()
                                              .toString(), "FORBIDDEN",
                                      "You do not have permission",
                                      HttpServletResponse.SC_FORBIDDEN,
                                      "FORBIDDEN", request.getRequestURI(), request.getMethod()));
    }
}
