package com.university.restaurant;

import com.fasterxml.jackson.databind.JsonNode;
import com.university.restaurant.common.enums.OrderItemStatus;
import com.university.restaurant.common.enums.OrderStatus;
import com.university.restaurant.common.enums.PaymentMethod;
import com.university.restaurant.common.enums.ReservationStatus;
import com.university.restaurant.common.enums.RoleType;
import com.university.restaurant.common.enums.TableStatus;
import com.university.restaurant.common.enums.UserStatus;
import com.university.restaurant.entity.Category;
import com.university.restaurant.entity.DiningTable;
import com.university.restaurant.entity.MenuItem;
import com.university.restaurant.entity.Order;
import com.university.restaurant.entity.OrderItem;
import com.university.restaurant.entity.Reservation;
import com.university.restaurant.entity.User;
import com.university.restaurant.repository.DiningTableRepository;
import com.university.restaurant.repository.OrderRepository;
import com.university.restaurant.repository.ReservationRepository;
import com.university.restaurant.support.IntegrationTestBase;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Map;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.is;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * [M3] Integration tests for Admin Portal: Dining Tables CRUD & guards,
 * Staff account lock/unlock, and Revenue & Top-5 Dishes Analytics (US-ADMIN-02, US-ADMIN-03).
 */
class AdminPortalIntegrationTest extends IntegrationTestBase {

    private static final ZoneId ZONE = ZoneId.of("Asia/Ho_Chi_Minh");

    @Autowired private DiningTableRepository diningTableRepository;
    @Autowired private ReservationRepository reservationRepository;
    @Autowired private OrderRepository orderRepository;

    private MockHttpSession sessionFor(RoleType role) throws Exception {
        return login(createUser(role, UserStatus.ACTIVE));
    }

    private ResultActions send(MockHttpServletRequestBuilder request, MockHttpSession session, Object body)
            throws Exception {
        if (session != null) {
            request.session(session);
        }
        if (body != null) {
            request.contentType("application/json").content(objectMapper.writeValueAsString(body));
        }
        return mockMvc.perform(request);
    }

    private JsonNode dataOf(ResultActions result) throws Exception {
        return objectMapper.readTree(result.andReturn().getResponse().getContentAsString()).path("data");
    }

    @Test
    void tablesCrud_enforcesUniqueCodeAndBlocksOccupiedOrConfirmedMaintenanceAndDelete() throws Exception {
        MockHttpSession admin = sessionFor(RoleType.ROLE_ADMIN);
        MockHttpSession staff = sessionFor(RoleType.ROLE_STAFF);

        // Staff cannot access /api/v1/admin/**
        send(get("/api/v1/admin/tables"), staff, null).andExpect(status().isForbidden());

        // Create table
        long freeId = dataOf(send(post("/api/v1/admin/tables"), admin,
                Map.of("tableCode", "A-01", "capacity", 4, "zone", "Main"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.tableCode", is("A-01")))).path("id").asLong();

        // Duplicate table code -> 409; invalid capacity -> 400
        send(post("/api/v1/admin/tables"), admin,
                Map.of("tableCode", "A-01", "capacity", 4, "zone", "Main"))
                .andExpect(status().isConflict());
        send(post("/api/v1/admin/tables"), admin,
                Map.of("tableCode", "A-02", "capacity", 0, "zone", "Main"))
                .andExpect(status().isBadRequest());

        // Occupied table cannot be set to MAINTENANCE or deleted
        DiningTable occupied = diningTableRepository.save(DiningTable.builder()
                .tableCode("A-03").capacity(4).zone("Main").status(TableStatus.OCCUPIED).build());
        send(put("/api/v1/admin/tables/" + occupied.getId()), admin,
                Map.of("tableCode", "A-03", "capacity", 4, "zone", "Main", "status", "MAINTENANCE"))
                .andExpect(status().isConflict());
        send(delete("/api/v1/admin/tables/" + occupied.getId()), admin, null)
                .andExpect(status().isConflict());

        // Table assigned to RES_CONFIRMED reservation cannot be set to MAINTENANCE or deleted
        DiningTable reserved = diningTableRepository.save(DiningTable.builder()
                .tableCode("A-04").capacity(4).zone("Main").status(TableStatus.RESERVED).build());
        User customer = createUser(RoleType.ROLE_CUSTOMER, UserStatus.ACTIVE);
        reservationRepository.save(Reservation.builder()
                .customer(customer)
                .diningTable(reserved)
                .reservationDateTime(LocalDateTime.now(ZONE).plusDays(1))
                .guestCount(4)
                .status(ReservationStatus.RES_CONFIRMED)
                .build());

        send(put("/api/v1/admin/tables/" + reserved.getId()), admin,
                Map.of("tableCode", "A-04", "capacity", 4, "zone", "Main", "status", "MAINTENANCE"))
                .andExpect(status().isConflict());
        send(delete("/api/v1/admin/tables/" + reserved.getId()), admin, null)
                .andExpect(status().isConflict());

        // Unused available table can be deleted cleanly
        send(delete("/api/v1/admin/tables/" + freeId), admin, null)
                .andExpect(status().isOk());
    }

    @Test
    void staffAccount_createLockPreventsLoginAndUnlockRestoresAccess() throws Exception {
        MockHttpSession admin = sessionFor(RoleType.ROLE_ADMIN);

        long staffId = dataOf(send(post("/api/v1/admin/staff"), admin, Map.of(
                "fullName", "New Waiter",
                "email", "waiter.locktest@taq.vn",
                "phone", "0912345678",
                "password", "StaffPass1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.locked", is(false)))).path("id").asLong();

        // Newly created staff can log in
        send(post("/api/v1/auth/login"), null,
                Map.of("email", "waiter.locktest@taq.vn", "password", "StaffPass1"))
                .andExpect(status().isOk());

        // Admin locks staff -> login blocked with deactivated message
        send(patch("/api/v1/admin/staff/" + staffId + "/lock"), admin, Map.of("locked", true))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.locked", is(true)));

        send(post("/api/v1/auth/login"), null,
                Map.of("email", "waiter.locktest@taq.vn", "password", "StaffPass1"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.message", containsString("deactivated")));

        // Admin unlocks staff -> login works again
        send(patch("/api/v1/admin/staff/" + staffId + "/lock"), admin, Map.of("locked", false))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.locked", is(false)));

        send(post("/api/v1/auth/login"), null,
                Map.of("email", "waiter.locktest@taq.vn", "password", "StaffPass1"))
                .andExpect(status().isOk());
    }

    @Test
    void revenueReports_handlesInvalidRangeEmptyRangeAndAggregatesPaidOrdersAndTopDishes() throws Exception {
        MockHttpSession admin = sessionFor(RoleType.ROLE_ADMIN);
        LocalDate today = LocalDate.now(ZONE);

        // startDate > endDate -> 400 Bad Request
        send(get("/api/v1/admin/reports")
                .param("startDate", today.plusDays(1).toString())
                .param("endDate", today.toString()), admin, null)
                .andExpect(status().isBadRequest());

        // Empty historical range -> 200 OK with clean zeros and 31 zero-filled daily entries
        send(get("/api/v1/admin/reports")
                .param("startDate", "2020-01-01")
                .param("endDate", "2020-01-31"), admin, null)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalRevenue", is(0)))
                .andExpect(jsonPath("$.data.averageOrderValue", is(0)))
                .andExpect(jsonPath("$.data.paidOrderCount", is(0)))
                .andExpect(jsonPath("$.data.dailyRevenue", hasSize(31)))
                .andExpect(jsonPath("$.data.dailyRevenue[0].date", is("2020-01-01")))
                .andExpect(jsonPath("$.data.dailyRevenue[0].revenue", is(0)))
                .andExpect(jsonPath("$.data.topDishes", hasSize(0)));

        // Seed 1 PAID order (2 dishes, plus 1 CANCELLED item) + 1 ACTIVE order (must be excluded)
        User customer = createUser(RoleType.ROLE_CUSTOMER, UserStatus.ACTIVE);
        Category cat = createCategory(true);
        MenuItem topDish = createDish(cat, "Signature Pho", true);
        topDish.setImageUrl("/images/dishes/pho.svg");
        menuItemRepository.save(topDish);
        MenuItem secondDish = createDish(cat, "Spring Roll", true);

        Order paidOrder = Order.builder()
                .customer(customer)
                .status(OrderStatus.PAID)
                .paymentMethod(PaymentMethod.CASH)
                .paidAt(LocalDateTime.now(ZONE))
                .totalAmount(new BigDecimal("500000.00"))
                .build();
        paidOrder.getItems().add(OrderItem.builder()
                .order(paidOrder).menuItem(topDish).quantity(4)
                .unitPrice(new BigDecimal("100000.00")).status(OrderItemStatus.SERVED).build());
        paidOrder.getItems().add(OrderItem.builder()
                .order(paidOrder).menuItem(secondDish).quantity(1)
                .unitPrice(new BigDecimal("100000.00")).status(OrderItemStatus.SERVED).build());
        paidOrder.getItems().add(OrderItem.builder()
                .order(paidOrder).menuItem(secondDish).quantity(9)
                .unitPrice(new BigDecimal("100000.00")).status(OrderItemStatus.CANCELLED).build());
        orderRepository.save(paidOrder);

        Order activeOrder = Order.builder()
                .customer(customer)
                .status(OrderStatus.ACTIVE)
                .totalAmount(new BigDecimal("999000.00"))
                .build();
        activeOrder.getItems().add(OrderItem.builder()
                .order(activeOrder).menuItem(secondDish).quantity(10)
                .unitPrice(new BigDecimal("99900.00")).status(OrderItemStatus.PENDING).build());
        orderRepository.save(activeOrder);

        send(get("/api/v1/admin/reports")
                .param("startDate", today.minusDays(1).toString())
                .param("endDate", today.plusDays(1).toString()), admin, null)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.paidOrderCount", is(1)))
                .andExpect(jsonPath("$.data.totalRevenue", is(500000.0)))
                .andExpect(jsonPath("$.data.averageOrderValue", is(500000.0)))
                .andExpect(jsonPath("$.data.dailyRevenue", hasSize(3)))
                .andExpect(jsonPath("$.data.dailyRevenue[1].revenue", is(500000.0)))
                .andExpect(jsonPath("$.data.dailyRevenue[1].orderCount", is(1)))
                .andExpect(jsonPath("$.data.topDishes", hasSize(2)))
                .andExpect(jsonPath("$.data.topDishes[0].name", is("Signature Pho")))
                .andExpect(jsonPath("$.data.topDishes[0].imageUrl", is("/images/dishes/pho.svg")))
                .andExpect(jsonPath("$.data.topDishes[0].quantitySold", is(4)));
    }
}
