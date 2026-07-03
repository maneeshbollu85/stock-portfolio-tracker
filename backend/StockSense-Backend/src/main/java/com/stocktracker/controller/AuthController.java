package com.stocktracker.controller;

import com.stocktracker.model.dto.LoginRequest;
import com.stocktracker.model.dto.RegisterRequest;
import com.stocktracker.model.entity.User;
import com.stocktracker.model.enums.Role;
import com.stocktracker.repository.UserRepository;
import com.stocktracker.util.JwtUtil;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import java.math.BigDecimal;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;

/**
 * Registration + login pages.
 */
@Controller
@RequiredArgsConstructor
public class AuthController {

    private static final int JWT_COOKIE_SECONDS_24H = 60 * 60 * 24; // 86400
    private static final int JWT_COOKIE_SECONDS_30D = 60 * 60 * 24 * 30;

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtUtil jwtUtil;

    @GetMapping("/register")
    public String registerPage(Model model) {
        model.addAttribute("registerRequest", new RegisterRequest());
        return "auth/register";
    }

    @PostMapping("/register")
    public String register(
            @Valid @ModelAttribute("registerRequest") RegisterRequest request,
            BindingResult bindingResult,
            Model model
    ) {
        if (bindingResult.hasErrors()) {
            return "auth/register";
        }

        if (!request.getPassword().equals(request.getConfirmPassword())) {
            model.addAttribute("formError", "Passwords do not match.");
            return "auth/register";
        }

        if (userRepository.existsByEmail(request.getEmail())) {
            model.addAttribute("formError", "Email is already registered. Please login instead.");
            return "auth/register";
        }

        User user = User.builder()
                .username(request.getFullName())
                .email(request.getEmail())
                .password(passwordEncoder.encode(request.getPassword()))
                .role(Role.USER)
                .virtualBalance(new BigDecimal("10000.00"))
                .build();

        userRepository.save(user);

        return "redirect:/login";
    }

    @GetMapping("/login")
    public String loginPage(Model model) {
        model.addAttribute("loginRequest", new LoginRequest());
        return "auth/login";
    }

    @PostMapping("/login")
    public String login(
            @Valid @ModelAttribute("loginRequest") LoginRequest request,
            BindingResult bindingResult,
            Model model,
            HttpServletResponse response
    ) {
        if (bindingResult.hasErrors()) {
            return "auth/login";
        }

        User user = userRepository.findByEmail(request.getEmail()).orElse(null);
        if (user == null) {
            model.addAttribute("loginError", "Invalid email or password");
            return "auth/login";
        }

        if (!passwordEncoder.matches(request.getPassword(), user.getPassword())) {
            model.addAttribute("loginError", "Invalid email or password");
            return "auth/login";
        }

        String token = jwtUtil.generateToken(user.getEmail());
        Cookie cookie = new Cookie("jwt", token);
        cookie.setHttpOnly(true);
        cookie.setPath("/");
        cookie.setMaxAge(request.isRememberMe() ? JWT_COOKIE_SECONDS_30D : JWT_COOKIE_SECONDS_24H);
        response.addCookie(cookie);

        return "redirect:/dashboard";
    }

    @GetMapping("/logout")
    public String logout(HttpServletResponse response) {
        Cookie cookie = new Cookie("jwt", "");
        cookie.setHttpOnly(true);
        cookie.setPath("/");
        cookie.setMaxAge(0);
        response.addCookie(cookie);
        return "redirect:/login";
    }
}
