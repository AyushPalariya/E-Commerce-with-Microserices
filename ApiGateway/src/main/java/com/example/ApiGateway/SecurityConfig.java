package com.example.ApiGateway;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpStatus;
import jakarta.servlet.DispatcherType;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.provisioning.InMemoryUserDetailsManager;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.web.servlet.config.annotation.EnableWebMvc;

import java.time.LocalDateTime;
import java.util.Map;

@Configuration
@EnableWebMvc
public class SecurityConfig {
    @Autowired
    private JwtFilter jwtFilter;
    private String[] publicUrls=
            {
                    "/products/search/**",
                    "/products/images/**",
                    "/products/getAll",
                    "/products/get/**",
                    "/home/**",
                    "/auth/**",
                    "/actuator/**",
                    "/payment/webhooks",
                    //swagger
                    "/swagger-ui/**",
                    "/webjars/**",
                    "/swagger-resources/**",
                    "/swagger-ui.html/**",
                    "/v3/api-docs/**",
                    "/user/v3/api-docs/**",
                    "/auth/v3/api-docs/**",
                    "/products/v3/api-docs/**",
                    "/payment/v3/api-docs/**",
                    "/order/v3/api-docs/**",
                    "/inventory/v3/api-docs/**"
            };
    private String[] admin_urls={
            //products
            "/products/add",
            "/products/update/**",
            "/products/bulk",
            "/products/verify",
            "/products/deleteCache",
            "/products/delete",
            "/products/deleteAll",
            //inventory
            "/inventory/**",
            //auth
            "/auth/delete/**",
            //orders
            "/order/internal/**",
            "/order/test",
            "/order/delete/**",
            "/order/getAllOrders",
            "/order/search",
            //user
            "/user/getAllProfile",
            "/user/search"
    };
    private String[] user_urls={
            "/order/place/**",
            "/order/my-orders",
            "/payment/**",
            "/user/profile",
            "/user/update",
            "/user/me",
            "/user/delete"
    };

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity httpSecurity){
        httpSecurity.csrf((csrf)->csrf.disable())
                .cors(Customizer.withDefaults())
                .formLogin(f->f.disable())
                .httpBasic(b->b.disable())
                .sessionManagement((sm)->sm.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(req->req
                        .dispatcherTypeMatchers(DispatcherType.ERROR).permitAll()
                        .requestMatchers(publicUrls).permitAll()
                        .requestMatchers(user_urls).hasAnyRole("ADMIN","USER")
                        .requestMatchers(admin_urls).hasRole("ADMIN")
                        .anyRequest().authenticated())
                .exceptionHandling(ex->ex.authenticationEntryPoint((request, response, authException) ->
                {

                    response.setStatus(HttpStatus.UNAUTHORIZED.value());
                    response.setContentType("application/json");
                    String message = "Unauthorized: " + authException.getMessage();
                    String attrError = request.getAttribute("error")!=null?(String) request.getAttribute("error"):"Authentication fail!";
                    Map<String, String> body = Map.of(
                            "error",attrError,
                            "message", message,
                            "status", String.valueOf(HttpStatus.UNAUTHORIZED),
                            "path", request.getRequestURI(),
                            "timestamp", LocalDateTime.now().toString()
                    );
                    response.getWriter().write(new ObjectMapper().writeValueAsString(body));
                })
                                .accessDeniedHandler(((request, response, accessDeniedException) -> {
                                    response.setStatus(HttpStatus.FORBIDDEN.value());
                                    response.setContentType("application/json");
                                    Map<String, String> body = Map.of(
                                            "error",accessDeniedException.getMessage(),
                                            "message", "Access denied: insufficient privileges",
                                            "status", String.valueOf(HttpStatus.FORBIDDEN),
                                            "path", request.getRequestURI(),
                                            "timestamp", LocalDateTime.now().toString()
                                    );
                                    response.getWriter().write(new ObjectMapper().writeValueAsString(body));
                                }))
                ).addFilterBefore(jwtFilter, UsernamePasswordAuthenticationFilter.class);

        return httpSecurity.build();

    }
    //auto generawted password not show
    @Bean
    public UserDetailsService userDetailsService() {
        return new InMemoryUserDetailsManager();
    }
}
