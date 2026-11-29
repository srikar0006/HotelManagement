package com.hotel.api;

import com.hotel.app.HotelApiApplication;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasItems;
import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.hasItem;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Tests the booking endpoints through the real Spring stack (controllers, interceptor, error handler)
 * with MockMvc. "Now" is frozen at Sunday 10 Jan 2027, 10:00 IST. Each test gets a fresh app context.
 */
@SpringBootTest(classes = HotelApiApplication.class,
        properties = {"hotel.storage=memory", "hotel.fixed-time=2027-01-10T04:30:00Z"})
@AutoConfigureMockMvc
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_EACH_TEST_METHOD)
class BookingApiTest {

    @Autowired
    private MockMvc mvc;

    private String receptionist;

    @BeforeEach
    void logIn() throws Exception {
        receptionist = login("priya", "priya123");
    }

    private String login(String username, String password) throws Exception {
        String body = mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"" + username + "\",\"password\":\"" + password + "\"}"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return JsonPath.read(body, "$.token");
    }

    /** A DOUBLE for Asha (G-1001), Wed 13 - Thu 14 Jan: 1 weekday night = ₹4,000 + 12% GST = ₹4,480. */
    private static String doubleRoomJson(String guestId, String checkIn, String checkOut) {
        return """
                {"guestId":"%s","checkIn":"%s","checkOut":"%s","roomType":"DOUBLE","adults":2,"depositMethod":"UPI"}
                """.formatted(guestId, checkIn, checkOut);
    }

    private ResultActions book(String token, String key, String json) throws Exception {
        var request = post("/api/bookings").header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON).content(json);
        if (key != null) {
            request = request.header("Idempotency-Key", key);
        }
        return mvc.perform(request);
    }

    private String bookingId(ResultActions result) throws Exception {
        return JsonPath.read(result.andReturn().getResponse().getContentAsString(), "$.id");
    }

    @Test
    void bookingReturns201WithMoneyAsPaiseAndText() throws Exception {
        book(receptionist, "key-1", doubleRoomJson("G-1001", "2027-01-13", "2027-01-14"))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", containsString("/api/bookings/BK-")))
                .andExpect(jsonPath("$.status", is("CONFIRMED")))
                .andExpect(jsonPath("$.total.paise", is(448_000)))
                .andExpect(jsonPath("$.total.formatted", is("₹4,480.00")))
                .andExpect(jsonPath("$.allowedActions", hasItems("cancel", "check-in", "no-show")));
    }

    @Test
    void missingIdempotencyKeyIsBadRequest() throws Exception {
        book(receptionist, null, doubleRoomJson("G-1001", "2027-01-13", "2027-01-14"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code", is("BAD_REQUEST")))
                .andExpect(jsonPath("$.message", containsString("Idempotency-Key")));
    }

    @Test
    void sameIdempotencyKeyReturnsTheSameBooking() throws Exception {
        String json = doubleRoomJson("G-1001", "2027-01-13", "2027-01-14");
        String first = bookingId(book(receptionist, "same-key", json).andExpect(status().isCreated()));
        String second = bookingId(book(receptionist, "same-key", json).andExpect(status().isCreated()));
        org.junit.jupiter.api.Assertions.assertEquals(first, second);

        mvc.perform(get("/api/bookings").header(HttpHeaders.AUTHORIZATION, "Bearer " + receptionist))
                .andExpect(jsonPath("$.length()", is(1)));
    }

    @Test
    void withoutTokenIsUnauthorized() throws Exception {
        mvc.perform(get("/api/bookings"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code", is("UNAUTHORIZED")));
    }

    @Test
    void wrongPasswordIsUnauthorized() throws Exception {
        mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"priya\",\"password\":\"guess\"}"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void housekeeperMayNotBook() throws Exception {
        String housekeeper = login("meena", "meena123");
        book(housekeeper, "key-hk", doubleRoomJson("G-1001", "2027-01-13", "2027-01-14"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code", is("FORBIDDEN")));
    }

    @Test
    void checkOutBeforeCheckInIsConflictWithDomainMessage() throws Exception {
        book(receptionist, "key-bad", doubleRoomJson("G-1001", "2027-01-14", "2027-01-13"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code", is("CONFLICT")))
                .andExpect(jsonPath("$.message", containsString("must be after check-in")));
    }

    @Test
    void blacklistedGuestIsRefused() throws Exception {
        book(receptionist, "key-bl", doubleRoomJson("G-1005", "2027-01-13", "2027-01-14"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message", containsString("blacklisted")));
    }

    @Test
    void missingFieldIsBadRequest() throws Exception {
        book(receptionist, "key-nf", "{\"checkIn\":\"2027-01-13\",\"checkOut\":\"2027-01-14\"}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message", containsString("guestId")));
    }

    @Test
    void unknownBookingIsNotFound() throws Exception {
        mvc.perform(get("/api/bookings/BK-NOPE").header(HttpHeaders.AUTHORIZATION, "Bearer " + receptionist))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code", is("NOT_FOUND")));
    }

    @Test
    void illegalTransitionIsConflictAndActionsFollowTheStateMachine() throws Exception {
        String id = bookingId(book(receptionist, "key-c", doubleRoomJson("G-1001", "2027-01-13", "2027-01-14")));

        mvc.perform(post("/api/bookings/" + id + "/cancel").header(HttpHeaders.AUTHORIZATION, "Bearer " + receptionist)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"reason\":\"plans changed\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status", is("CANCELLED")))
                .andExpect(jsonPath("$.allowedActions.length()", is(0)));

        mvc.perform(post("/api/bookings/" + id + "/check-in").header(HttpHeaders.AUTHORIZATION, "Bearer " + receptionist))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message", containsString("CANCELLED to CHECKED_IN")));
    }

    @Test
    void fullStayThroughTheApi() throws Exception {
        String auth = "Bearer " + receptionist;
        String id = bookingId(book(receptionist, "key-stay", doubleRoomJson("G-1003", "2027-01-10", "2027-01-11")));

        mvc.perform(post("/api/bookings/" + id + "/check-in").header(HttpHeaders.AUTHORIZATION, auth))
                .andExpect(jsonPath("$.status", is("CHECKED_IN")))
                .andExpect(jsonPath("$.allowedActions", hasItem("check-out")));
        mvc.perform(post("/api/bookings/" + id + "/services").header(HttpHeaders.AUTHORIZATION, auth)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"type\":\"BREAKFAST\",\"quantity\":2}"))
                .andExpect(jsonPath("$.total.formatted", is("₹1,200.00")));

        String folio = mvc.perform(get("/api/bookings/" + id + "/folio").header(HttpHeaders.AUTHORIZATION, auth))
                .andReturn().getResponse().getContentAsString();
        Integer due = JsonPath.read(folio, "$.balanceDue.paise");
        mvc.perform(post("/api/bookings/" + id + "/payments").header(HttpHeaders.AUTHORIZATION, auth)
                        .header("Idempotency-Key", "pay-1").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"parts\":[{\"method\":\"CASH\",\"paise\":" + due + "}]}"))
                .andExpect(jsonPath("$.balanceDue.paise", is(0)));

        mvc.perform(post("/api/bookings/" + id + "/check-out").header(HttpHeaders.AUTHORIZATION, auth))
                .andExpect(jsonPath("$.status", is("CHECKED_OUT")));
        mvc.perform(get("/api/bookings/" + id + "/invoice").header(HttpHeaders.AUTHORIZATION, auth))
                .andExpect(jsonPath("$.status", is("FINAL")))
                .andExpect(jsonPath("$.balanceDue.paise", is(0)));
    }

    @Test
    void quoteShowsBreakdown() throws Exception {
        mvc.perform(post("/api/quotes").header(HttpHeaders.AUTHORIZATION, "Bearer " + receptionist)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(doubleRoomJson("G-1004", "2027-01-15", "2027-01-17")))   // Fri + Sat
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.surcharges.formatted", is("₹1,600.00")))          // 2 x 20% of ₹4,000
                .andExpect(jsonPath("$.discountDescription", containsString("Loyalty 15%")))
                .andExpect(jsonPath("$.nights.length()", is(2)));
    }

    @Test
    void corsAllowsTheReactDevServer() throws Exception {
        mvc.perform(options("/api/bookings").header("Origin", "http://localhost:5173")
                        .header("Access-Control-Request-Method", "POST")
                        .header("Access-Control-Request-Headers", "Authorization,Idempotency-Key"))
                .andExpect(status().isOk())
                .andExpect(header().string("Access-Control-Allow-Origin", "http://localhost:5173"));

        mvc.perform(options("/api/bookings").header("Origin", "http://evil.example")
                        .header("Access-Control-Request-Method", "POST"))
                .andExpect(header().string("Access-Control-Allow-Origin", not("http://evil.example")));
    }
}
