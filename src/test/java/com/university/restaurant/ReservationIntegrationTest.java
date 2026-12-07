package com.university.restaurant;

import com.university.restaurant.common.enums.ReservationStatus;
import com.university.restaurant.common.enums.RoleType;
import com.university.restaurant.common.enums.UserStatus;
import com.university.restaurant.entity.Reservation;
import com.university.restaurant.repository.ReservationRepository;
import com.university.restaurant.support.IntegrationTestBase;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.ResultActions;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Map;

import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.is;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Customer table booking rules (US-CUST-02). */
class ReservationIntegrationTest extends IntegrationTestBase {

    private static final String URL = "/api/v1/customer/reservations";
    private static final ZoneId ZONE = ZoneId.of("Asia/Ho_Chi_Minh");

    @Autowired private ReservationRepository reservationRepository;

    private MockHttpSession customerSession() throws Exception {
        return login(createUser(RoleType.ROLE_CUSTOMER, UserStatus.ACTIVE));
    }

    private LocalDateTime tomorrowAt(int hour, int minute) {
        return LocalDate.now(ZONE).plusDays(1).atTime(hour, minute);
    }

    private ResultActions book(MockHttpSession session, LocalDateTime time, int guests) throws Exception {
        return mockMvc.perform(post(URL).session(session).contentType("application/json")
                .content(objectMapper.writeValueAsString(Map.of(
                        "reservationDateTime", time.toString(),
                        "guestCount", guests))));
    }

    private Long bookedId(MockHttpSession session, LocalDateTime time) throws Exception {
        String body = book(session, time, 2).andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return objectMapper.readTree(body).path("data").path("id").asLong();
    }

    @Test
    void create_returnsPendingBooking() throws Exception {
        book(customerSession(), tomorrowAt(18, 0), 4)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.status", is("RES_PENDING")))
                .andExpect(jsonPath("$.data.guestCount", is(4)));
    }

    @Test
    void create_rejectsGuestCountOutsideOneToTwelve() throws Exception {
        MockHttpSession session = customerSession();
        book(session, tomorrowAt(18, 0), 0).andExpect(status().isBadRequest());
        book(session, tomorrowAt(18, 0), 13).andExpect(status().isBadRequest());
    }

    @Test
    void create_rejectsLessThanOneHourAhead() throws Exception {
        book(customerSession(), LocalDateTime.now(ZONE).plusMinutes(30).withNano(0), 2)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message", is("Please book at least 1 hour in advance.")));
    }

    @Test
    void create_enforcesOpeningHours() throws Exception {
        MockHttpSession session = customerSession();
        LocalDate day = LocalDate.now(ZONE).plusDays(2);

        book(session, day.atTime(9, 59), 2).andExpect(status().isBadRequest());
        book(session, day.atTime(21, 31), 2).andExpect(status().isBadRequest());
        book(session, day.atTime(10, 0), 2).andExpect(status().isCreated());
        book(session, day.atTime(21, 30), 2).andExpect(status().isCreated());
    }

    @Test
    void create_blocksOverlapWithinTwoHours() throws Exception {
        MockHttpSession session = customerSession();
        bookedId(session, tomorrowAt(18, 0));

        book(session, tomorrowAt(19, 59), 2).andExpect(status().isConflict());
        book(session, tomorrowAt(16, 1), 2).andExpect(status().isConflict());
        book(session, tomorrowAt(20, 0), 2).andExpect(status().isCreated());
    }

    @Test
    void list_andCancel_areLimitedToOwner() throws Exception {
        MockHttpSession owner = customerSession();
        MockHttpSession other = customerSession();
        Long id = bookedId(owner, tomorrowAt(18, 0));

        mockMvc.perform(get(URL).session(owner)).andExpect(jsonPath("$.data", hasSize(1)));
        mockMvc.perform(get(URL).session(other)).andExpect(jsonPath("$.data", hasSize(0)));
        mockMvc.perform(patch(URL + "/" + id + "/cancel").session(other))
                .andExpect(status().isNotFound());

        mockMvc.perform(patch(URL + "/" + id + "/cancel").session(owner))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status", is("RES_CANCELLED")));

        // A cancelled booking no longer blocks the time slot.
        book(owner, tomorrowAt(18, 0), 2).andExpect(status().isCreated());
    }

    @Test
    void cancel_rejectsConfirmedBooking() throws Exception {
        MockHttpSession session = customerSession();
        Long id = bookedId(session, tomorrowAt(18, 0));

        Reservation reservation = reservationRepository.findById(id).orElseThrow();
        reservation.setStatus(ReservationStatus.RES_CONFIRMED);
        reservationRepository.save(reservation);

        mockMvc.perform(patch(URL + "/" + id + "/cancel").session(session))
                .andExpect(status().isConflict());
    }

    @Test
    void staffCannotUseCustomerEndpoint() throws Exception {
        MockHttpSession staff = login(createUser(RoleType.ROLE_STAFF, UserStatus.ACTIVE));
        mockMvc.perform(get(URL).session(staff)).andExpect(status().isForbidden());
    }
}
