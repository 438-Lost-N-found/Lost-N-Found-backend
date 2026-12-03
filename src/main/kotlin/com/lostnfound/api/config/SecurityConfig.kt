
package com.lostnfound.api.config

import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.http.HttpMethod
import org.springframework.security.config.annotation.web.builders.HttpSecurity
import org.springframework.security.web.SecurityFilterChain
import org.springframework.web.cors.CorsConfiguration
import org.springframework.web.cors.UrlBasedCorsConfigurationSource

@Configuration
class SecurityConfig {

    @Bean
    fun securityFilterChain(http: HttpSecurity): SecurityFilterChain{
        http.cors {
            it.configurationSource(
                UrlBasedCorsConfigurationSource().apply{
                    registerCorsConfiguration("/**", CorsConfiguration().apply {
                        allowedOrigins = listOf("http://localhost:8081")
                        allowedMethods = listOf("GET", "POST", "OPTIONS")
                        allowedHeaders = listOf("*")


                    })
                }
            )
        }

            .csrf { it.disable() }
            .authorizeHttpRequests {
                it.requestMatchers("/", "/reset-password.html", "/actuator/health", "/error").permitAll()
                it.requestMatchers(HttpMethod.POST, "/api/auth/register", "/api/auth/login", "/api/auth/google").permitAll()
                it.anyRequest().authenticated()
            }
            .oauth2ResourceServer {
                it.jwt { }
            }

        return http.build()
    }
}
