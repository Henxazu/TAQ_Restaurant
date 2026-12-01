package com.university.restaurant.support;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.university.restaurant.common.enums.RoleType;
import com.university.restaurant.common.enums.UserStatus;
import com.university.restaurant.entity.Category;
import com.university.restaurant.entity.MenuItem;
import com.university.restaurant.entity.User;
import com.university.restaurant.repository.CategoryRepository;
import com.university.restaurant.repository.MenuItemRepository;
import com.university.restaurant.repository.UserRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Shared base for MockMvc integration tests (H2 in MySQL mode, rolled back after each test).
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
public abstract class IntegrationTestBase {

    protected static final String PASSWORD = "Passw0rd1";
    private static final AtomicInteger SEQ = new AtomicInteger(1000);

    @Autowired protected MockMvc mockMvc;
    @Autowired protected ObjectMapper objectMapper;
    @Autowired protected UserRepository userRepository;
    @Autowired protected CategoryRepository categoryRepository;
    @Autowired protected MenuItemRepository menuItemRepository;
    @Autowired protected PasswordEncoder passwordEncoder;

    protected User createUser(RoleType role, UserStatus status) {
        int n = SEQ.incrementAndGet();
        return userRepository.save(User.builder()
                .fullName("Test " + role.name() + " " + n)
                .email("user" + n + "@test.vn")
                .phone("09" + String.format("%08d", n))
                .passwordHash(passwordEncoder.encode(PASSWORD))
                .role(role)
                .status(status)
                .build());
    }

    protected Category createCategory(boolean active) {
        int n = SEQ.incrementAndGet();
        return categoryRepository.save(Category.builder().name("Cat " + n).isActive(active).build());
    }

    protected MenuItem createDish(Category category, String name, boolean available) {
        return menuItemRepository.save(MenuItem.builder()
                .category(category)
                .name(name)
                .price(new BigDecimal("100000.00"))
                .isAvailable(available)
                .build());
    }

    /** Logs in through the real endpoint and returns the authenticated HTTP session. */
    protected MockHttpSession login(User user) throws Exception {
        var result = mockMvc.perform(post("/api/v1/auth/login")
                        .contentType("application/json")
                        .content(objectMapper.writeValueAsString(
                                Map.of("email", user.getEmail(), "password", PASSWORD))))
                .andExpect(status().isOk())
                .andReturn();
        return (MockHttpSession) result.getRequest().getSession(false);
    }
}
