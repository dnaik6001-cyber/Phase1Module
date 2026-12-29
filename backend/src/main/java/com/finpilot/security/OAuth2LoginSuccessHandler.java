package com.finpilot.security;

import com.finpilot.auth.dto.AuthDtos;
import com.finpilot.auth.service.AuthService;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.Map;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.core.user.OAuth2User;
import org.springframework.security.oauth2.client.authentication.OAuth2AuthenticationToken;
import org.springframework.security.web.authentication.AuthenticationSuccessHandler;
import org.springframework.stereotype.Component;

@Component
public class OAuth2LoginSuccessHandler implements AuthenticationSuccessHandler {
    private final AuthService auth;
    private final String frontendUrl;

    public OAuth2LoginSuccessHandler(AuthService auth, @Value("${app.frontend-url}") String frontendUrl) {
        this.auth = auth;
        this.frontendUrl = frontendUrl;
    }

    @Override
    public void onAuthenticationSuccess(HttpServletRequest request, HttpServletResponse response,
                                        Authentication authentication) throws IOException, ServletException {
        OAuth2AuthenticationToken oauth = (OAuth2AuthenticationToken) authentication;
        OAuth2User principal = oauth.getPrincipal();
        Map<String, Object> attributes = principal.getAttributes();
        String provider = oauth.getAuthorizedClientRegistrationId();
        String subject = string(attributes.get(provider.equals("google") ? "sub" : "id"));
        String email = string(attributes.get("email"));
        if (provider.equals("google") && !Boolean.TRUE.equals(attributes.get("email_verified"))) {
            response.sendRedirect(frontendUrl + "/login?oauthError=email_unverified");
            return;
        }
        String firstName = string(attributes.get("given_name"));
        String lastName = string(attributes.get("family_name"));
        if (firstName == null) firstName = string(attributes.get("first_name"));
        if (lastName == null) lastName = string(attributes.get("last_name"));
        if ((firstName == null || lastName == null) && attributes.get("name") instanceof String fullName) {
            String[] parts = fullName.trim().split("\\s+", 2);
            if (firstName == null) firstName = parts[0];
            if (lastName == null) lastName = parts.length > 1 ? parts[1] : "User";
        }
        AuthDtos.TokenResponse tokens = auth.socialLogin(provider, subject, email, firstName, lastName,
                request.getHeader("User-Agent"));
        response.sendRedirect(frontendUrl + "/oauth/callback#accessToken=" + tokens.accessToken()
                + "&refreshToken=" + tokens.refreshToken());
    }

    private String string(Object value) {
        return value instanceof String text && !text.isBlank() ? text : null;
    }
}
