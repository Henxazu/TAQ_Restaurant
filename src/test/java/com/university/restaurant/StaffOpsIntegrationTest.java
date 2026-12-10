package com.university.restaurant;

import com.fasterxml.jackson.databind.JsonNode;
import com.university.restaurant.common.enums.OrderStatus;
import com.university.restaurant.common.enums.ReservationStatus;
import com.university.restaurant.common.enums.RoleType;
import com.university.restaurant.common.enums.TableStatus;
import com.university.restaurant.common.enums.UserStatus;
import com.university.restaurant.entity.DiningTable;
import com.university.restaurant.entity.MenuItem;
import com.university.restaurant.repository.DiningTableRepository;
import com.university.restaurant.repository.OrderRepository;
import com.university.restaurant.repository.ReservationRepository;
import com.university.restaurant.support.IntegrationTestBase;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.is;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * [M3] Integration tests for Staff Operations (US-STAFF-01, US-STAFF-02, US-STAFF-03)
 * and Staff add-on dish endpoint.
 */
class StaffOpsIntegrationTest extends IntegrationTestBase {

    private static final ZoneId ZONE = ZoneId.of("Asia/Ho_Chi_Minh");

    @Autowired private DiningTableRepository diningTableRepository;
    @Autowired private ReservationRepository reservationRepository;
    @Autowired private OrderRepository orderRepository;

    private MockHttpSession sessionFor(RoleType role) throws Exception {
        return login(createUser(role, UserStatus.ACTIVE));
    }

    private DiningTable createTable(String code, int capacity) {
        return diningTableRepository.save(DiningTable.builder()
                .tableCode(code)
                .capacity(capacity)
                .zone("Floor 1")
                .status(TableStatus.AVAILABLE)
                .build());
    }

    private ResultActions send(MockHttpServletRequestBuilder request, MockHttpSession session, Object body)
            throws Exception {
        request.session(session);
        if (body != null) {
            request.contentType("application/json").content(objectMapper.writeValueAsString(body));
        }
        return mockMvc.perform(request);
    }

    private JsonNode dataOf(ResultActions result) throws Exception {
        return objectMapper.readTree(result.andReturn().getResponse().getContentAsString()).path("data");
    }

    private long createBooking(MockHttpSession customer, int daysAhead, int hour, int guests, MenuItem dish)
            throws Exception {
        String time = LocalDate.now(ZONE).plusDays(daysAhead).atTime(hour, 0).toString();
        Object payload = dish == null
                ? Map.of("reservationDateTime", time, "guestCount", guests)
                : Map.of("reservationDateTime", time, "guestCount", guests,
                        "items", List.of(Map.of("menuItemId", dish.getId(), "quantity", 2)));
        return dataOf(send(post("/api/v1/customer/reservations"), customer, payload)
                .andExpect(status().isCreated())).path("id").asLong();
    }

    @Test
    void assignTable_enforcesCapacityAndPreventsOverlap() throws Exception {
        MockHttpSession staff = sessionFor(RoleType.ROLE_STAFF);
        MockHttpSession cust1 = sessionFor(RoleType.ROLE_CUSTOMER);
        MockHttpSession cust2 = sessionFor(RoleType.ROLE_CUSTOMER);

        DiningTable smallTable = createTable("S-01", 2);
        DiningTable largeTable = createTable("S-02", 6);

        long res1 = createBooking(cust1, 1, 18, 4, null);
        long res2 = createBooking(cust2, 1, 19, 4, null);

        // Table-only booking exposes empty preOrderItems list (never null)
        send(get("/api/v1/staff/reservations"), staff, null)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].preOrderItems", hasSize(0)));

        // Capacity < guestCount rejected (400)
        send(post("/api/v1/staff/reservations/" + res1 + "/assign"), staff,
                Map.of("tableId", smallTable.getId()))
                .andExpect(status().isBadRequest());

        // Valid assignment succeeds -> RES_CONFIRMED
        send(post("/api/v1/staff/reservations/" + res1 + "/assign"), staff,
                Map.of("tableId", largeTable.getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status", is("RES_CONFIRMED")));

        // Overlapping booking on same table within 2h -> 409 Conflict
        send(post("/api/v1/staff/reservations/" + res2 + "/assign"), staff,
                Map.of("tableId", largeTable.getId()))
                .andExpect(status().isConflict());
    }

    @Test
    void rejectAndNoShow_cancelPreOrderAndReleaseTable() throws Exception {
        MockHttpSession staff = sessionFor(RoleType.ROLE_STAFF);
        MockHttpSession cust1 = sessionFor(RoleType.ROLE_CUSTOMER);
        MockHttpSession cust2 = sessionFor(RoleType.ROLE_CUSTOMER);
        MenuItem dish = createDish(createCategory(true), "Grilled Pork", true);
        DiningTable table = createTable("S-03", 4);

        // Reject pending booking -> RES_REJECTED + pre-order CANCELLED
        long resReject = createBooking(cust1, 1, 18, 2, dish);
        send(post("/api/v1/staff/reservations/" + resReject + "/reject"), staff,
                Map.of("reason", "Fully booked"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status", is("RES_REJECTED")));
        assertThat(orderRepository.findFirstByReservationIdOrderByIdDesc(resReject).orElseThrow().getStatus())
                .isEqualTo(OrderStatus.CANCELLED);

        // Confirmed booking marked no-show -> RES_NO_SHOW + pre-order CANCELLED + table AVAILABLE
        long resNoShow = createBooking(cust2, 1, 19, 2, dish);
        send(post("/api/v1/staff/reservations/" + resNoShow + "/assign"), staff,
                Map.of("tableId", table.getId()))
                .andExpect(status().isOk());
        send(post("/api/v1/staff/reservations/" + resNoShow + "/no-show"), staff, null)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status", is("RES_NO_SHOW")));
        assertThat(orderRepository.findFirstByReservationIdOrderByIdDesc(resNoShow).orElseThrow().getStatus())
                .isEqualTo(OrderStatus.CANCELLED);
        assertThat(diningTableRepository.findById(table.getId()).orElseThrow().getStatus())
                .isEqualTo(TableStatus.AVAILABLE);
    }

    @Test
    void checkIn_staffAddOn_itemProgression_andAtomicIdempotentCheckout() throws Exception {
        MockHttpSession staff = sessionFor(RoleType.ROLE_STAFF);
        MockHttpSession customer = sessionFor(RoleType.ROLE_CUSTOMER);
        MenuItem steak = createDish(createCategory(true), "Beef Steak", true);
        MenuItem tea = createDish(createCategory(true), "Peach Tea", true);
        DiningTable table = createTable("S-04", 4);

        long resId = createBooking(customer, 1, 18, 2, steak);
        // Pre-order booking exposes preOrderItems on dashboard and reservations endpoint
        send(get("/api/v1/staff/dashboard"), staff, null)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.pendingReservations[0].preOrderItems", hasSize(1)))
                .andExpect(jsonPath("$.data.pendingReservations[0].preOrderItems[0].name", is("Beef Steak")))
                .andExpect(jsonPath("$.data.pendingReservations[0].preOrderItems[0].quantity", is(2)));

        send(post("/api/v1/staff/reservations/" + resId + "/assign"), staff,
                Map.of("tableId", table.getId())).andExpect(status().isOk());

        JsonNode activeOrder = dataOf(send(post("/api/v1/staff/reservations/" + resId + "/check-in"), staff, null)
                .andExpect(status().isOk()));
        long orderId = activeOrder.path("orderId").asLong();
        long preOrderItemId = activeOrder.path("items").get(0).path("id").asLong();

        assertThat(diningTableRepository.findById(table.getId()).orElseThrow().getStatus())
                .isEqualTo(TableStatus.OCCUPIED);

        // Customer is forbidden from using Staff add-on endpoint
        send(post("/api/v1/staff/orders/" + orderId + "/items"), customer,
                Map.of("items", List.of(Map.of("menuItemId", tea.getId(), "quantity", 1))))
                .andExpect(status().isForbidden());

        // Staff appends add-on dish -> subtotal recalculates (200k + 100k = 300k)
        JsonNode updated = dataOf(send(post("/api/v1/staff/orders/" + orderId + "/items"), staff,
                Map.of("items", List.of(Map.of("menuItemId", tea.getId(), "quantity", 1))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalAmount", is(300000.0))));
        long addedItemId = updated.path("items").get(1).path("id").asLong();

        // Invalid skip transition PENDING -> SERVED blocked (409)
        send(patch("/api/v1/staff/order-items/" + preOrderItemId + "/status"), staff,
                Map.of("status", "SERVED")).andExpect(status().isConflict());

        // Valid progression: preOrderItem PENDING -> COOKING -> SERVED; addedItem PENDING -> CANCELLED
        send(patch("/api/v1/staff/order-items/" + preOrderItemId + "/status"), staff,
                Map.of("status", "COOKING")).andExpect(status().isOk());
        // Cannot checkout while COOKING/PENDING items exist
        send(post("/api/v1/staff/orders/" + orderId + "/checkout"), staff,
                Map.of("paymentMethod", "CASH")).andExpect(status().isConflict());

        send(patch("/api/v1/staff/order-items/" + preOrderItemId + "/status"), staff,
                Map.of("status", "SERVED")).andExpect(status().isOk());
        send(patch("/api/v1/staff/order-items/" + addedItemId + "/status"), staff,
                Map.of("status", "CANCELLED")).andExpect(status().isOk());

        // Invalid backward transition SERVED -> COOKING blocked (409)
        send(patch("/api/v1/staff/order-items/" + preOrderItemId + "/status"), staff,
                Map.of("status", "COOKING")).andExpect(status().isConflict());

        // Atomic checkout -> PAID, Reservation COMPLETED, Table AVAILABLE, cancelled dish excluded (200k)
        JsonNode firstInvoice = dataOf(send(post("/api/v1/staff/orders/" + orderId + "/checkout"), staff,
                Map.of("paymentMethod", "BANK_TRANSFER"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status", is("PAID")))
                .andExpect(jsonPath("$.data.itemCount", is(1)))
                .andExpect(jsonPath("$.data.grandTotal", is(200000.0))));

        assertThat(reservationRepository.findById(resId).orElseThrow().getStatus())
                .isEqualTo(ReservationStatus.COMPLETED);
        assertThat(diningTableRepository.findById(table.getId()).orElseThrow().getStatus())
                .isEqualTo(TableStatus.AVAILABLE);

        // Staff cannot append dishes after order is PAID
        send(post("/api/v1/staff/orders/" + orderId + "/items"), staff,
                Map.of("items", List.of(Map.of("menuItemId", tea.getId(), "quantity", 1))))
                .andExpect(status().isConflict());

        // Idempotent double-submit returns the same invoice cleanly
        JsonNode secondInvoice = dataOf(send(post("/api/v1/staff/orders/" + orderId + "/checkout"), staff,
                Map.of("paymentMethod", "BANK_TRANSFER"))
                .andExpect(status().isOk()));
        assertThat(secondInvoice.path("invoiceNumber").asText())
                .isEqualTo(firstInvoice.path("invoiceNumber").asText());
        assertThat(secondInvoice.path("grandTotal").decimalValue())
                .isEqualByComparingTo(firstInvoice.path("grandTotal").decimalValue());

        // Dashboard loads cleanly after checkout
        send(get("/api/v1/staff/dashboard"), staff, null)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.refreshSeconds", is(10)));
    }
}
