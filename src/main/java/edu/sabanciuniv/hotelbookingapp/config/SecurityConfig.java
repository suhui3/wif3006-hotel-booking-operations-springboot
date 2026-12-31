package edu.sabanciuniv.hotelbookingapp.config;

import edu.sabanciuniv.hotelbookingapp.security.CustomAuthenticationSuccessHandler;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.authentication.DisabledException;
import org.springframework.security.config.annotation.authentication.builders.AuthenticationManagerBuilder;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.util.matcher.AntPathRequestMatcher;
import org.springframework.security.web.util.matcher.OrRequestMatcher;

@Configuration
@EnableWebSecurity
@RequiredArgsConstructor
public class SecurityConfig {

    private final UserDetailsService userDetailsService;
    private final CustomAuthenticationSuccessHandler customAuthenticationSuccessHandler;

    @Bean
    public static PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    public SecurityFilterChain filterChain(HttpSecurity http) throws Exception {

        http.csrf(csrf -> csrf.requireCsrfProtectionMatcher(new OrRequestMatcher(
                new AntPathRequestMatcher("/admin/users/*/status", "POST"),
                new AntPathRequestMatcher("/forgot-password", "POST"),
                new AntPathRequestMatcher("/reset-password/**", "POST"),
                new AntPathRequestMatcher("/booking/payment", "POST"),
                new AntPathRequestMatcher("/customer/bookings/*/cancel", "POST"),
                new AntPathRequestMatcher("/customer/bookings/*/review", "POST"),
                new AntPathRequestMatcher("/customer/bookings/*/service-requests", "POST"),
                new AntPathRequestMatcher("/staff/service-requests/*/status", "POST"),
                new AntPathRequestMatcher("/manager/bookings/*/status", "POST"))));

        http.authorizeHttpRequests((authorize) ->
                        authorize.requestMatchers("/css/**", "/js/**", "/webjars/**", "/img/**").permitAll()
                                .requestMatchers("/", "/index", "/login", "/register/**").permitAll()
                                .requestMatchers("/forgot-password", "/reset-password/**").permitAll()
                                .requestMatchers("/admin/**").hasRole("ADMIN")
                                .requestMatchers("/customer/**").hasRole("CUSTOMER")
                                .requestMatchers("/manager/**").hasRole("HOTEL_MANAGER")
                                .requestMatchers("/staff/**").hasRole("HOTEL_STAFF")
                                .requestMatchers("/booking/**").hasRole("CUSTOMER")
                                .anyRequest().authenticated())
                .formLogin(
                        form -> form
                                .loginPage("/login")
                                .loginProcessingUrl("/login")
                                .successHandler(customAuthenticationSuccessHandler)
                                .failureHandler((request, response, exception) -> {
                                    boolean deactivated = exception instanceof DisabledException
                                            && passwordEncoder().matches(request.getParameter("password"),
                                                    userDetailsService.loadUserByUsername(request.getParameter("username")).getPassword());
                                    response.sendRedirect(request.getContextPath()
                                            + (deactivated ? "/login?deactivated=true" : "/login?error"));
                                })
                                .permitAll())
                .logout(
                        logout -> logout
                                .logoutRequestMatcher(new AntPathRequestMatcher("/logout"))
                                .permitAll()
                );
        return http.build();
    }

    @Autowired
    public void configureGlobal(AuthenticationManagerBuilder auth) throws Exception {
        auth
                .userDetailsService(userDetailsService)
                .passwordEncoder(passwordEncoder());
    }

}
