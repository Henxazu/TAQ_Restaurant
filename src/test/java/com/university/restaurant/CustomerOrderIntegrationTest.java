package com.university.restaurant;

import com.university.restaurant.common.enums.RoleType;
import com.university.restaurant.common.enums.TableStatus;
import com.university.restaurant.common.enums.UserStatus;
import com.university.restaurant.entity.DiningTable;
import com.university.restaurant.entity.MenuItem;
import com.university.restaurant.repository.DiningTableRepository;
import com.university.restaurant.support.IntegrationTestBase;
import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;

import static org.hamcrest.Matchers.is;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** [M2] Pre-order, add-on ordering, cancel dish and request bill. */
class CustomerOrderIntegrationTest extends IntegrationTestBase {

    private static final String ACTIVE = "/api/v1/customer/orders/active";

    @Autowired private DiningTableRepository tables;

    private MockHttpSession as(RoleType role) throws Exception {
        return login(createUser(role, UserStatus.ACTIVE));
    }

    private DiningTable table(String code) {
        return tables.save(DiningTable.builder().tableCode(code).capacity(4).zone("A")
                .status(TableStatus.AVAILABLE).build());
    }

    private ResultActions send(MockHttpServletRequestBuilder request, MockHttpSession session, Object body)
            throws Exception {
        request.session(session);
        if (body != null) {
            request.contentType("application/json").content(objectMapper.writeValueAsString(body));
        }
        return mockMvc.perform(request);
    }

    private JsonNode data(ResultActions result) throws Exception {
        return objectMapper.readTree(result.andReturn().getResponse().getContentAsString()).path("data");
    }

    private Map<String, Object> cart(MenuItem dish, int quantity) {
        return Map.of("items", List.of(Map.of("menuItemId", dish.getId(), "quantity", quantity)));
    }

    private ResultActions book(MockHttpSession customer, int daysAhead, MenuItem dish) throws Exception {
        String time = LocalDate.now(ZoneId.of("Asia/Ho_Chi_Minh")).plusDays(daysAhead).atTime(18, 0).toString();
        Object body = dish == null
                ? Map.of("reservationDateTime", time, "guestCount", 2)
                : Map.of("reservationDateTime", time, "guestCount", 2,
                        "items", List.of(Map.of("menuItemId", dish.getId(), "quantity", 2)));
        return send(post("/api/v1/customer/reservations"), customer, body);
    }

    private void setStatus(MockHttpSession staff, long itemId, String value) throws Exception {
        send(patch("/api/v1/staff/order-items/" + itemId + "/status"), staff, Map.of("status", value))
                .andExpect(status().isOk());
    }

    @Test
    void fullDiningFlow() throws Exception {
        MockHttpSession customer = as(RoleType.ROLE_CUSTOMER);
        MockHttpSession staff = as(RoleType.ROLE_STAFF);
        MenuItem dish = createDish(createCategory(true), "Pho", true);
        DiningTable table = table("X-01");

        long reservationId = data(book(customer, 1, dish).andExpect(status().isCreated())).path("id").asLong();

        // A pre-order is not an active table order before check-in.
        send(get(ACTIVE), customer, null).andExpect(jsonPath("$.data").doesNotExist());

        send(post("/api/v1/staff/reservations/" + reservationId + "/assign"), staff,
                Map.of("tableId", table.getId())).andExpect(status().isOk());
        send(post("/api/v1/staff/reservations/" + reservationId + "/check-in"), staff, null)
                .andExpect(status().isOk());

        JsonNode order = data(send(get(ACTIVE), customer, null).andExpect(status().isOk()));
        long first = order.path("items").get(0).path("id").asLong();

        order = data(send(post(ACTIVE + "/items"), customer, cart(dish, 1)).andExpect(status().isOk()));
        long second = order.path("items").get(1).path("id").asLong();

        send(post(ACTIVE + "/request-bill"), customer, null).andExpect(status().isConflict());
        send(patch(ACTIVE + "/items/" + second + "/cancel"), customer, null).andExpect(status().isOk());
        setStatus(staff, first, "COOKING");
        send(patch(ACTIVE + "/items/" + first + "/cancel"), customer, null).andExpect(status().isConflict());
        setStatus(staff, first, "SERVED");

        send(post(ACTIVE + "/request-bill"), customer, null)
                .andExpect(jsonPath("$.data.status", is("PAYMENT_REQUESTED")));
        send(post(ACTIVE + "/items"), customer, cart(dish, 1)).andExpect(status().isConflict());
    }

    @Test
    void preOrder_rejectsSoldOutDish() throws Exception {
        MenuItem soldOut = createDish(createCategory(true), "Gone", false);
        book(as(RoleType.ROLE_CUSTOMER), 1, soldOut).andExpect(status().isConflict());
    }
}
