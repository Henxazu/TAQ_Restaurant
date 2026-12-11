package com.university.restaurant;

import com.university.restaurant.common.enums.OrderItemStatus;
import com.university.restaurant.common.enums.OrderStatus;
import com.university.restaurant.common.enums.RoleType;
import com.university.restaurant.common.enums.UserStatus;
import com.university.restaurant.entity.Category;
import com.university.restaurant.entity.MenuItem;
import com.university.restaurant.entity.Order;
import com.university.restaurant.entity.OrderItem;
import com.university.restaurant.entity.User;
import com.university.restaurant.repository.OrderRepository;
import com.university.restaurant.support.IntegrationTestBase;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.mock.web.MockHttpSession;

import java.math.BigDecimal;
import java.util.Map;

import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.is;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.forwardedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Auth, registration and role-based access (HTTP 401/403) - US-AUTH-01 and RBAC matrix. */
class AuthRbacIntegrationTest extends IntegrationTestBase {

    @Autowired private OrderRepository orderRepository;

    private String registerJson(String email, String phone, String confirm) throws Exception {
        return objectMapper.writeValueAsString(Map.of(
                "fullName", "New Customer", "email", email, "phone", phone,
                "password", "Abc123", "confirmPassword", confirm));
    }

    // ----- Registration -----

    @Test
    void register_validRequest_returns201WithCustomerRole() throws Exception {
        mockMvc.perform(post("/api/v1/auth/register").contentType("application/json")
                        .content(registerJson("fresh@test.vn", "0911111111", "Abc123")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.success", is(true)))
                .andExpect(jsonPath("$.data.role", is("ROLE_CUSTOMER")));
    }

    @Test
    void register_duplicateEmail_returns409() throws Exception {
        User existing = createUser(RoleType.ROLE_CUSTOMER, UserStatus.ACTIVE);
        mockMvc.perform(post("/api/v1/auth/register").contentType("application/json")
                        .content(registerJson(existing.getEmail(), "0922222222", "Abc123")))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message", is("Email or phone number is already registered")));
    }

    @Test
    void register_duplicatePhone_returns409() throws Exception {
        User existing = createUser(RoleType.ROLE_CUSTOMER, UserStatus.ACTIVE);
        mockMvc.perform(post("/api/v1/auth/register").contentType("application/json")
                        .content(registerJson("other@test.vn", existing.getPhone(), "Abc123")))
                .andExpect(status().isConflict());
    }

    @Test
    void register_passwordMismatch_returns400() throws Exception {
        mockMvc.perform(post("/api/v1/auth/register").contentType("application/json")
                        .content(registerJson("mismatch@test.vn", "0933333333", "Different1")))
                .andExpect(status().isBadRequest());
    }

    @Test
    void register_invalidPhone_returns400() throws Exception {
        mockMvc.perform(post("/api/v1/auth/register").contentType("application/json")
                        .content(registerJson("badphone@test.vn", "12345", "Abc123")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.data.phone").exists());
    }

    // ----- Login -----

    @Test
    void login_redirectUrlMatchesRole() throws Exception {
        for (Map.Entry<RoleType, String> e : Map.of(
                RoleType.ROLE_CUSTOMER, "/menu",
                RoleType.ROLE_STAFF, "/staff/dashboard",
                RoleType.ROLE_ADMIN, "/admin/dashboard").entrySet()) {
            User u = createUser(e.getKey(), UserStatus.ACTIVE);
            mockMvc.perform(post("/api/v1/auth/login").contentType("application/json")
                            .content(objectMapper.writeValueAsString(
                                    Map.of("email", u.getEmail(), "password", PASSWORD))))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.data.redirectUrl", is(e.getValue())));
        }
    }

    @Test
    void login_wrongPassword_returns401() throws Exception {
        User u = createUser(RoleType.ROLE_CUSTOMER, UserStatus.ACTIVE);
        mockMvc.perform(post("/api/v1/auth/login").contentType("application/json")
                        .content(objectMapper.writeValueAsString(
                                Map.of("email", u.getEmail(), "password", "WrongPass1"))))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void login_lockedAccount_isBlockedWithDeactivatedMessage() throws Exception {
        User locked = createUser(RoleType.ROLE_STAFF, UserStatus.LOCKED);
        mockMvc.perform(post("/api/v1/auth/login").contentType("application/json")
                        .content(objectMapper.writeValueAsString(
                                Map.of("email", locked.getEmail(), "password", PASSWORD))))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.message",
                        is("Your account has been deactivated. Please contact the restaurant.")));
    }

    // ----- RBAC -----

    @Test
    void anonymous_onProtectedEndpoints_returns401Json() throws Exception {
        mockMvc.perform(get("/api/v1/admin/menu/items"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.success", is(false)));
        mockMvc.perform(get("/api/v1/customer/orders/active")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/v1/auth/me")).andExpect(status().isUnauthorized());
    }

    @Test
    void anonymous_canReadPublicMenu() throws Exception {
        mockMvc.perform(get("/api/v1/menu")).andExpect(status().isOk());
        mockMvc.perform(get("/api/v1/menu/categories")).andExpect(status().isOk());
    }

    @Test
    void anonymous_canAccessStaticPortalShells_whileProtectedApisRemain401() throws Exception {
        mockMvc.perform(get("/"))
                .andExpect(status().isOk())
                .andExpect(forwardedUrl("/index.html"));
        mockMvc.perform(get("/menu"))
                .andExpect(status().isOk())
                .andExpect(forwardedUrl("/js/customer/index.html"));
        mockMvc.perform(get("/staff/dashboard"))
                .andExpect(status().isOk())
                .andExpect(forwardedUrl("/staff/index.html"));
        mockMvc.perform(get("/staff/invoice"))
                .andExpect(status().isOk())
                .andExpect(forwardedUrl("/staff/invoice.html"));
        mockMvc.perform(get("/admin/dashboard"))
                .andExpect(status().isOk())
                .andExpect(forwardedUrl("/admin/index.html"));

        // All five static HTML portal targets resolve 200 OK
        mockMvc.perform(get("/index.html")).andExpect(status().isOk());
        mockMvc.perform(get("/js/customer/index.html")).andExpect(status().isOk());
        mockMvc.perform(get("/staff/index.html")).andExpect(status().isOk());
        mockMvc.perform(get("/staff/invoice.html")).andExpect(status().isOk());
        mockMvc.perform(get("/admin/index.html")).andExpect(status().isOk());

        // API endpoints remain strictly protected (401 JSON for anonymous, 403 JSON for wrong role)
        mockMvc.perform(get("/api/v1/staff/dashboard"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.success", is(false)));
        mockMvc.perform(get("/api/v1/admin/tables"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.success", is(false)));

        MockHttpSession customerSession = login(createUser(RoleType.ROLE_CUSTOMER, UserStatus.ACTIVE));
        mockMvc.perform(get("/api/v1/staff/dashboard").session(customerSession))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/v1/admin/tables").session(customerSession))
                .andExpect(status().isForbidden());
    }

    @Test
    void customer_onAdminAndStaffEndpoints_returns403() throws Exception {
        MockHttpSession session = login(createUser(RoleType.ROLE_CUSTOMER, UserStatus.ACTIVE));
        Category cat = createCategory(true);
        MenuItem dish = createDish(cat, "Dish A", true);

        mockMvc.perform(get("/api/v1/admin/menu/items").session(session))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.success", is(false)));
        mockMvc.perform(get("/api/v1/admin/menu/categories").session(session))
                .andExpect(status().isForbidden());
        mockMvc.perform(patch("/api/v1/staff/menu/" + dish.getId() + "/stock").session(session))
                .andExpect(status().isForbidden());
    }

    @Test
    void staff_cannotAccessAdminEndpoints_butCanToggleStock() throws Exception {
        MockHttpSession session = login(createUser(RoleType.ROLE_STAFF, UserStatus.ACTIVE));
        MenuItem dish = createDish(createCategory(true), "Dish B", true);

        mockMvc.perform(get("/api/v1/admin/menu/items").session(session))
                .andExpect(status().isForbidden());
        mockMvc.perform(patch("/api/v1/staff/menu/" + dish.getId() + "/stock")
                        .param("isAvailable", "false").session(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.isAvailable", is(false)))
                .andExpect(jsonPath("$.message", is("Dish marked as Out of Stock")));
    }

    @Test
    void admin_canAccessAdminAndStaffEndpoints() throws Exception {
        MockHttpSession session = login(createUser(RoleType.ROLE_ADMIN, UserStatus.ACTIVE));
        MenuItem dish = createDish(createCategory(true), "Dish C", false);

        mockMvc.perform(get("/api/v1/admin/menu/items").session(session)).andExpect(status().isOk());
        mockMvc.perform(patch("/api/v1/staff/menu/" + dish.getId() + "/stock").session(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.isAvailable", is(true))); // flipped
    }

    @Test
    void logout_invalidatesSession() throws Exception {
        MockHttpSession session = login(createUser(RoleType.ROLE_CUSTOMER, UserStatus.ACTIVE));
        mockMvc.perform(get("/api/v1/auth/me").session(session)).andExpect(status().isOk());
        mockMvc.perform(post("/api/v1/auth/logout").session(session)).andExpect(status().isOk());
        mockMvc.perform(get("/api/v1/auth/me").session(session)).andExpect(status().isUnauthorized());
    }

    // ----- Order history -----

    @Test
    void orderHistory_requiresAuthentication() throws Exception {
        mockMvc.perform(get("/api/v1/auth/history/orders")).andExpect(status().isUnauthorized());
    }

    @Test
    void orderHistory_returnsOnlyOwnOrdersNewestFirst() throws Exception {
        User me = createUser(RoleType.ROLE_CUSTOMER, UserStatus.ACTIVE);
        User other = createUser(RoleType.ROLE_CUSTOMER, UserStatus.ACTIVE);
        MenuItem dish = createDish(createCategory(true), "History Dish", true);

        Order paid = saveOrder(me, OrderStatus.PAID, new BigDecimal("300000.00"));
        addItem(paid, dish, 3, OrderItemStatus.SERVED);
        Order active = saveOrder(me, OrderStatus.ACTIVE, BigDecimal.ZERO);
        addItem(active, dish, 2, OrderItemStatus.PENDING);
        addItem(active, dish, 5, OrderItemStatus.CANCELLED); // excluded from running total
        saveOrder(other, OrderStatus.ACTIVE, BigDecimal.ZERO);
        orderRepository.flush();

        mockMvc.perform(get("/api/v1/auth/history/orders").session(login(me)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data", hasSize(2)))
                .andExpect(jsonPath("$.data[0].orderId", is(active.getId().intValue())))
                .andExpect(jsonPath("$.data[0].totalAmount", is(200000.0)))
                .andExpect(jsonPath("$.data[1].status", is("PAID")))
                .andExpect(jsonPath("$.data[1].totalAmount", is(300000.0)))
                .andExpect(jsonPath("$.data[1].items[0].lineTotal", is(300000.0)));
    }

    private Order saveOrder(User customer, OrderStatus status, BigDecimal total) {
        return orderRepository.save(Order.builder()
                .customer(customer).status(status).totalAmount(total).build());
    }

    private void addItem(Order order, MenuItem dish, int qty, OrderItemStatus status) {
        order.getItems().add(OrderItem.builder().order(order).menuItem(dish)
                .quantity(qty).unitPrice(dish.getPrice()).status(status).build());
        orderRepository.save(order);
    }
}
