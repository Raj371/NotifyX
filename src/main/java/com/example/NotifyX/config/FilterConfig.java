package com.example.NotifyX.config;

import com.example.NotifyX.auth.filter.ServiceJwtAuthenticationFilter;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class FilterConfig {

    @Bean
    public FilterRegistrationBean<ServiceJwtAuthenticationFilter>
    jwtFilterRegistration(ServiceJwtAuthenticationFilter filter) {

        FilterRegistrationBean<ServiceJwtAuthenticationFilter> registration =
                new FilterRegistrationBean<>();

        registration.setFilter(filter);
        registration.setEnabled(false);

        return registration;
    }
}