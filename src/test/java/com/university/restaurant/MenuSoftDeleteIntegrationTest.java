package com.university.restaurant;

import com.university.restaurant.common.enums.RoleType;
import com.university.restaurant.common.enums.UserStatus;
import com.university.restaurant.entity.Category;
import com.university.restaurant.entity.MenuItem;
import com.university.restaurant.support.IntegrationTestBase;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpSession;

import java.math.BigDecimal;
import java.util.Map;

import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.not;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Menu catalog behavior: soft delete, public filtering and admin validation (US-CUST-01, US-ADMIN-01). */
class MenuSoftDeleteIntegrationTest extends IntegrationTestBase {

    private MockHttpSession adminSession() throws Exception {
        return login(createUser(RoleType.ROLE_ADMIN, UserStatus.ACTIVE));
    }

    @Test
    void softDelete_keepsRowButHidesDishEverywhere() throws Exception {
        MockHttpSession admin = adminSession();
        Category cat = createCategory(true);
        MenuItem dish = createDish(cat, "Doomed Dish", true);

        mockMvc.perform(delete("/api/v1/admin/menu/items/" + dish.getId()).session(admin))
                .andExpect(status().isOk());

        MenuItem stored = menuItemRepository.findById(dish.getId()).orElseThrow();
        assertTrue(stored.getIsDeleted(), "row must be kept with is_deleted = true");
        assertFalse(stored.getIsAvailable(), "soft-deleted dish must be unavailable");

        mockMvc.perform(get("/api/v1/menu").param("categoryId", cat.getId().toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data", hasSize(0)));
        mockMvc.perform(get("/api/v1/admin/menu/items").param("categoryId", cat.getId().toString())
                        .session(admin))
                .andExpect(jsonPath("$.data", hasSize(0)));
        mockMvc.perform(get("/api/v1/menu/" + dish.getId())).andExpect(status().isNotFound());
        mockMvc.perform(patch("/api/v1/staff/menu/" + dish.getId() + "/stock").session(admin))
                .andExpect(status().isNotFound());
        mockMvc.perform(delete("/api/v1/admin/menu/items/" + dish.getId()).session(admin))
                .andExpect(status().isNotFound());
    }

    @Test
    void publicMenu_hidesInactiveCategories() throws Exception {
        Category inactive = createCategory(false);
        createDish(inactive, "Hidden Dish", true);
        Category active = createCategory(true);
        createDish(active, "Visible Dish", true);

        mockMvc.perform(get("/api/v1/menu"))
                .andExpect(jsonPath("$.data[*].name", hasItem("Visible Dish")))
                .andExpect(jsonPath("$.data[*].name", not(hasItem("Hidden Dish"))));
        mockMvc.perform(get("/api/v1/menu/categories"))
                .andExpect(jsonPath("$.data[*].id", hasItem(active.getId().intValue())))
                .andExpect(jsonPath("$.data[*].id", not(hasItem(inactive.getId().intValue()))));
    }

    @Test
    void publicMenu_availableOnlyAndStockBadge() throws Exception {
        Category cat = createCategory(true);
        createDish(cat, "In Stock", true);
        createDish(cat, "Sold Out", false);
        String catId = cat.getId().toString();

        mockMvc.perform(get("/api/v1/menu").param("categoryId", catId))
                .andExpect(jsonPath("$.data", hasSize(2)));
        mockMvc.perform(get("/api/v1/menu").param("categoryId", catId).param("availableOnly", "true"))
                .andExpect(jsonPath("$.data", hasSize(1)))
                .andExpect(jsonPath("$.data[0].isAvailable", is(true)));
    }

    @Test
    void publicMenu_keywordIsCaseInsensitiveAndTrimmed_emptyResultMessage() throws Exception {
        Category cat = createCategory(true);
        createDish(cat, "Steak Special", true);
        String catId = cat.getId().toString();

        mockMvc.perform(get("/api/v1/menu").param("categoryId", catId).param("keyword", "  sTEAK "))
                .andExpect(jsonPath("$.data", hasSize(1)));
        mockMvc.perform(get("/api/v1/menu").param("categoryId", catId).param("keyword", "zzz-none"))
                .andExpect(jsonPath("$.data", hasSize(0)))
                .andExpect(jsonPath("$.message", is("No dishes found matching your criteria")));
    }

    @Test
    void adminCreateDish_validatesPrice() throws Exception {
        MockHttpSession admin = adminSession();
        Category cat = createCategory(true);

        mockMvc.perform(post("/api/v1/admin/menu/items").session(admin).contentType("application/json")
                        .content(objectMapper.writeValueAsString(Map.of(
                                "categoryId", cat.getId(), "name", "Free Lunch", "price", 0))))
                .andExpect(status().isBadRequest());

        mockMvc.perform(post("/api/v1/admin/menu/items").session(admin).contentType("application/json")
                        .content(objectMapper.writeValueAsString(Map.of(
                                "categoryId", cat.getId(), "name", "Paid Lunch",
                                "price", new BigDecimal("99000.00")))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.isAvailable", is(true)));

        // Newly created dish is immediately visible on the public menu.
        mockMvc.perform(get("/api/v1/menu").param("categoryId", cat.getId().toString()))
                .andExpect(jsonPath("$.data[0].name", is("Paid Lunch")));
    }
}
