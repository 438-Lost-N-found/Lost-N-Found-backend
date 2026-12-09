package com.lostnfound.api.config

import org.springframework.beans.factory.annotation.Value
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.security.config.Customizer
import org.springframework.http.HttpMethod
import org.springframework.security.authorization.AuthorizationDecision
import org.springframework.security.config.annotation.web.builders.HttpSecurity
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator
import org.springframework.security.oauth2.core.OAuth2Error
import org.springframework.security.oauth2.core.OAuth2TokenValidator
import org.springframework.security.oauth2.core.OAuth2TokenValidatorResult
import org.springframework.security.oauth2.jwt.Jwt
import org.springframework.security.oauth2.jwt.JwtDecoder
import org.springframework.security.oauth2.jwt.JwtValidators
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder
import org.springframework.security.web.SecurityFilterChain
import org.springframework.web.cors.CorsConfiguration
import org.springframework.web.cors.CorsConfigurationSource
import org.springframework.web.cors.UrlBasedCorsConfigurationSource
import org.springframework.security.oauth2.jose.jws.SignatureAlgorithm

@Configuration
class SecurityConfig {

    @Bean
    fun jwtDecoder(@Value("\${supabase.url}") supabaseUrl: String): JwtDecoder {
        val issuer = "${supabaseUrl.trimEnd('/')}/auth/v1"
        val decoder = NimbusJwtDecoder
            .withJwkSetUri("$issuer/.well-known/jwks.json")
            .jwsAlgorithm(SignatureAlgorithm.ES256)
            .build()

        val audienceValidator = OAuth2TokenValidator<Jwt> { jwt ->
            if (jwt.audience?.contains("authenticated") == true) {
                OAuth2TokenValidatorResult.success()
            } else {
                OAuth2TokenValidatorResult.failure(
                    OAuth2Error("invalid_token", "Required audience is missing", null)
                )
            }
        }

        decoder.setJwtValidator(
            DelegatingOAuth2TokenValidator(
                JwtValidators.createDefaultWithIssuer(issuer),
                audienceValidator
            )
        )
        return decoder
    }

    @Bean
    fun securityFilterChain(
        http: HttpSecurity,
        corsConfigurationSource: CorsConfigurationSource,
        adminAuthorizationService: AdminAuthorizationService
    ): SecurityFilterChain {
        http
            .cors { it.configurationSource(corsConfigurationSource) }
            .csrf { it.disable() }
            .oauth2ResourceServer { it.jwt(Customizer.withDefaults()) }
            .authorizeHttpRequests {
                it.requestMatchers(
                    "/",
                    "/reset-password.html",
                    "/actuator/health",
                    "/error"
                ).permitAll()


                it.requestMatchers(
                    HttpMethod.POST,
                    "/api/auth/register",
                    "/api/auth/login",
                    "/api/auth/google"
                ).permitAll()

                it.requestMatchers("/api/v1/admin/**")
                    .access { authentication, _ ->
                        AuthorizationDecision(
                            adminAuthorizationService.isAdmin(
                                authentication.get()
                            )
                        )
                    }

                it.anyRequest().authenticated()
            }

        return http.build()
    }

    @Bean
    fun corsConfigurationSource(
        @Value("\${app.cors.allowed-origins:http://localhost:8081}") allowedOrigins: String
    ): CorsConfigurationSource {
        val configuration = CorsConfiguration()

        configuration.allowedOrigins = allowedOrigins.split(',')
            .map(String::trim)
            .filter(String::isNotEmpty)

        configuration.allowedMethods = listOf(
            "GET",
            "POST",
            "PUT",
            "PATCH",
            "DELETE",
            "OPTIONS"
        )

        configuration.allowedHeaders = listOf(
            "Content-Type",
            "Authorization",
            "Accept"
        )

        configuration.allowCredentials = false
        configuration.maxAge = 3600L

        val source = UrlBasedCorsConfigurationSource()
        source.registerCorsConfiguration("/**", configuration)

        return source
    }
}
