package com.convention.config;

import com.convention.repository.UserRepository;
import com.convention.security.SecurityUtils;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.HandlerInterceptor;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/**
 * Tant que le mot de passe est provisoire, seules la lecture du compte et le changement de mot de passe sont permis.
 */
@Configuration
public class MotDePasseProvisoireInterceptor implements WebMvcConfigurer {

    private final UserRepository userRepository;

    public MotDePasseProvisoireInterceptor(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry
            .addInterceptor(
                new HandlerInterceptor() {
                    @Override
                    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) throws Exception {
                        boolean provisoire = SecurityUtils.getCurrentUserLogin()
                            .flatMap(userRepository::findOneWithAuthoritiesByLogin)
                            .map(u -> u.isDoitChangerMotDePasse())
                            .orElse(false);
                        if (provisoire) {
                            response.setStatus(HttpServletResponse.SC_FORBIDDEN);
                            response.setContentType("application/json");
                            response.getWriter().write("{\"message\":\"error.motdepasse.provisoire\"}");
                            return false;
                        }
                        return true;
                    }
                }
            )
            .addPathPatterns("/api/**")
            .excludePathPatterns("/api/account", "/api/account/change-password", "/api/authenticate");
    }
}
