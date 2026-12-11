package com.university.restaurant.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.ViewControllerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/**
 * [M1] Forwards clean role-portal URLs matching {@code AuthUserDto.redirectUrl}
 * to static HTML shells under {@code src/main/resources/static/}.
 */
@Configuration
public class WebConfig implements WebMvcConfigurer {

    @Override
    public void addViewControllers(ViewControllerRegistry registry) {
        registry.addViewController("/").setViewName("forward:/index.html");
        registry.addViewController("/menu").setViewName("forward:/js/customer/index.html");
        registry.addViewController("/staff/dashboard").setViewName("forward:/staff/index.html");
        registry.addViewController("/staff/invoice").setViewName("forward:/staff/invoice.html");
        registry.addViewController("/admin/dashboard").setViewName("forward:/admin/index.html");
    }
}
