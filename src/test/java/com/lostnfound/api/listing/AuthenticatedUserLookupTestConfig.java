
package com.lostnfound.api.listing;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.security.oauth2.jwt.JwtDecoder;

import static org.mockito.Mockito.mock;

@TestConfiguration
public class AuthenticatedUserLookupTestConfig {

    @Bean
    public AuthenticatedUserLookup authenticatedUserLookup() {
        return mock(AuthenticatedUserLookup.class);
    }

    @Bean
    public JwtDecoder jwtDecoder() {
        return mock(JwtDecoder.class);
    }
}
