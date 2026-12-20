package edu.sst.homerepairservicehub;

import com.jayway.jsonpath.JsonPath;
import edu.sst.homerepairservicehub.entity.QuoteStatus;
import edu.sst.homerepairservicehub.repository.BookingRepository;
import edu.sst.homerepairservicehub.repository.QuoteRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class FinalProjectWorkflowTests {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private BookingRepository bookingRepository;

    @Autowired
    private QuoteRepository quoteRepository;

    @Test
    void fullEndToEndWorkflowWithPrivacyAndNotifications() throws Exception {
        String suffix = UUID.randomUUID().toString().substring(0, 8);
        String customerToken = registerAndGetToken("Sam Customer", "customer-" + suffix + "@example.test", "CUSTOMER");
        String winnerToken = registerAndGetToken("Winner Plumbing", "winner-" + suffix + "@example.test", "PROVIDER");
        String otherToken = registerAndGetToken("Other Plumbing", "other-" + suffix + "@example.test", "PROVIDER");

        // Unauthenticated access rejected
        mockMvc.perform(get("/api/requests"))
                .andExpect(status().isUnauthorized());

        // Customer posts plumbing job with private exact address
        String requestBody = mockMvc.perform(post("/api/requests")
                        .header(HttpHeaders.AUTHORIZATION, bearer(customerToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "title": "Leaking kitchen tap",
                                  "description": "Kitchen tap leaks at the base",
                                  "category": "Plumbing",
                                  "area": "North District",
                                  "exactAddress": "42B Maple Street, Apt 301",
                                  "preferredDate": "2026-12-30",
                                  "tags": ["plumbing"]
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("OPEN"))
                .andExpect(jsonPath("$.exactAddress").value("42B Maple Street, Apt 301"))
                .andReturn().getResponse().getContentAsString();
        Long requestId = JsonPath.<Number>read(requestBody, "$.id").longValue();

        // Customer uploads a photo
        MockMultipartFile photo = new MockMultipartFile(
                "file", "tap.png", MediaType.IMAGE_PNG_VALUE, new byte[]{(byte) 137, 80, 78, 71});
        mockMvc.perform(multipart("/api/requests/{id}/photo", requestId)
                        .file(photo)
                        .header(HttpHeaders.AUTHORIZATION, bearer(customerToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.photoUrl").value("/api/requests/" + requestId + "/photo"));

        mockMvc.perform(get("/api/requests/{id}/photo", requestId)
                        .header(HttpHeaders.AUTHORIZATION, bearer(winnerToken)))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.CONTENT_TYPE, MediaType.IMAGE_PNG_VALUE));

        // Providers browse open requests filtered by category/area — exactAddress MUST be hidden
        mockMvc.perform(get("/api/requests")
                        .param("category", "plumbing")
                        .param("area", "north district")
                        .header(HttpHeaders.AUTHORIZATION, bearer(winnerToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.id == " + requestId + ")].exactAddress").isEmpty());

        // Customer cannot submit quotes (RBAC -> 403)
        mockMvc.perform(post("/api/requests/{id}/quotes", requestId)
                        .header(HttpHeaders.AUTHORIZATION, bearer(customerToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"price\":100.00,\"proposedDate\":\"2026-12-30\"}"))
                .andExpect(status().isForbidden());

        // Both providers submit quotes
        String q1Body = mockMvc.perform(post("/api/requests/{id}/quotes", requestId)
                        .header(HttpHeaders.AUTHORIZATION, bearer(winnerToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"price\":120.00,\"proposedDate\":\"2026-12-30\",\"notes\":\"Can fix same day\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("PENDING"))
                .andReturn().getResponse().getContentAsString();
        Long winningQuoteId = JsonPath.<Number>read(q1Body, "$.id").longValue();

        // Duplicate active quote from same provider -> 409 Conflict
        mockMvc.perform(post("/api/requests/{id}/quotes", requestId)
                        .header(HttpHeaders.AUTHORIZATION, bearer(winnerToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"price\":110.00,\"proposedDate\":\"2026-12-31\"}"))
                .andExpect(status().isConflict());

        String q2Body = mockMvc.perform(post("/api/requests/{id}/quotes", requestId)
                        .header(HttpHeaders.AUTHORIZATION, bearer(otherToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"price\":150.00,\"proposedDate\":\"2026-12-31\"}"))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        Long losingQuoteId = JsonPath.<Number>read(q2Body, "$.id").longValue();

        // Customer compares both quotes
        mockMvc.perform(get("/api/requests/{id}/quotes", requestId)
                        .header(HttpHeaders.AUTHORIZATION, bearer(customerToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)));

        // Losing provider sees only their own quote
        mockMvc.perform(get("/api/requests/{id}/quotes", requestId)
                        .header(HttpHeaders.AUTHORIZATION, bearer(otherToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].id").value(losingQuoteId));

        // Customer accepts winning quote
        String bookingBody = mockMvc.perform(post("/api/quotes/{quoteId}/accept", winningQuoteId)
                        .header(HttpHeaders.AUTHORIZATION, bearer(customerToken)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("SCHEDULED"))
                .andExpect(jsonPath("$.agreedPrice").value(120.00))
                .andExpect(jsonPath("$.exactAddress").value("42B Maple Street, Apt 301"))
                .andReturn().getResponse().getContentAsString();
        Long bookingId = JsonPath.<Number>read(bookingBody, "$.id").longValue();

        // Competing quote is now REJECTED
        assertThat(quoteRepository.findById(losingQuoteId).orElseThrow().getStatus()).isEqualTo(QuoteStatus.REJECTED);

        // Further quotes rejected after booking -> 409
        mockMvc.perform(post("/api/requests/{id}/quotes", requestId)
                        .header(HttpHeaders.AUTHORIZATION, bearer(otherToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"price\":95.00,\"proposedDate\":\"2026-12-30\"}"))
                .andExpect(status().isConflict());

        // Losing provider CANNOT see exactAddress or access/update booking
        mockMvc.perform(get("/api/requests/{id}", requestId)
                        .header(HttpHeaders.AUTHORIZATION, bearer(otherToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.exactAddress").doesNotExist());

        mockMvc.perform(get("/api/bookings/{bookingId}", bookingId)
                        .header(HttpHeaders.AUTHORIZATION, bearer(otherToken)))
                .andExpect(status().isForbidden());

        mockMvc.perform(patch("/api/bookings/{bookingId}/status", bookingId)
                        .header(HttpHeaders.AUTHORIZATION, bearer(otherToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"IN_PROGRESS\"}"))
                .andExpect(status().isForbidden());

        // Winning provider sees exactAddress and completes job
        mockMvc.perform(get("/api/requests/{id}", requestId)
                        .header(HttpHeaders.AUTHORIZATION, bearer(winnerToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.exactAddress").value("42B Maple Street, Apt 301"));

        // Invalid jump SCHEDULED -> COMPLETED rejected (409)
        mockMvc.perform(patch("/api/bookings/{bookingId}/status", bookingId)
                        .header(HttpHeaders.AUTHORIZATION, bearer(winnerToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"COMPLETED\"}"))
                .andExpect(status().isConflict());

        // Valid transitions: SCHEDULED -> IN_PROGRESS -> COMPLETED
        mockMvc.perform(patch("/api/bookings/{bookingId}/status", bookingId)
                        .header(HttpHeaders.AUTHORIZATION, bearer(winnerToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"IN_PROGRESS\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("IN_PROGRESS"));

        mockMvc.perform(patch("/api/bookings/{bookingId}/status", bookingId)
                        .header(HttpHeaders.AUTHORIZATION, bearer(winnerToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"COMPLETED\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("COMPLETED"));

        // Winning provider received QUOTE_ACCEPTED notification; customer received 2 status notifications
        mockMvc.perform(get("/api/notifications")
                        .header(HttpHeaders.AUTHORIZATION, bearer(winnerToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].type").value("QUOTE_ACCEPTED"));

        String customerNotifications = mockMvc.perform(get("/api/notifications")
                        .header(HttpHeaders.AUTHORIZATION, bearer(customerToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)))
                .andReturn().getResponse().getContentAsString();
        Long firstNotifId = JsonPath.<Number>read(customerNotifications, "$[0].id").longValue();

        mockMvc.perform(patch("/api/notifications/{id}/read", firstNotifId)
                        .header(HttpHeaders.AUTHORIZATION, bearer(customerToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.read").value(true));
    }

    @Test
    void concurrentQuoteAcceptancesCreateExactlyOneBooking() throws Exception {
        String suffix = UUID.randomUUID().toString().substring(0, 8);
        String customerToken = registerAndGetToken("Race Customer", "race-c-" + suffix + "@example.test", "CUSTOMER");
        String p1Token = registerAndGetToken("Race Provider 1", "race-p1-" + suffix + "@example.test", "PROVIDER");
        String p2Token = registerAndGetToken("Race Provider 2", "race-p2-" + suffix + "@example.test", "PROVIDER");

        String reqBody = mockMvc.perform(post("/api/requests")
                        .header(HttpHeaders.AUTHORIZATION, bearer(customerToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "title": "Burst pipe",
                                  "description": "Under-sink pipe leaking badly",
                                  "category": "Plumbing",
                                  "area": "Central",
                                  "exactAddress": "101 River Road",
                                  "preferredDate": "2026-12-28"
                                }
                                """))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        Long requestId = JsonPath.<Number>read(reqBody, "$.id").longValue();

        Long q1 = submitQuoteAndGetId(requestId, p1Token, "200.00");
        Long q2 = submitQuoteAndGetId(requestId, p2Token, "210.00");

        ExecutorService pool = Executors.newFixedThreadPool(2);
        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch start = new CountDownLatch(1);

        try {
            Future<Integer> f1 = pool.submit(() -> {
                ready.countDown();
                start.await();
                MvcResult res = mockMvc.perform(post("/api/quotes/{id}/accept", q1)
                                .header(HttpHeaders.AUTHORIZATION, bearer(customerToken)))
                        .andReturn();
                return res.getResponse().getStatus();
            });
            Future<Integer> f2 = pool.submit(() -> {
                ready.countDown();
                start.await();
                MvcResult res = mockMvc.perform(post("/api/quotes/{id}/accept", q2)
                                .header(HttpHeaders.AUTHORIZATION, bearer(customerToken)))
                        .andReturn();
                return res.getResponse().getStatus();
            });

            ready.await();
            start.countDown();

            List<Integer> statuses = List.of(f1.get(), f2.get());
            assertThat(statuses).containsExactlyInAnyOrder(201, 409);
        } finally {
            pool.shutdown();
        }

        // Exactly one booking exists and the competing quote is closed
        assertThat(bookingRepository.findByRequest_Id(requestId)).isPresent();
        QuoteStatus s1 = quoteRepository.findById(q1).orElseThrow().getStatus();
        QuoteStatus s2 = quoteRepository.findById(q2).orElseThrow().getStatus();
        assertThat(List.of(s1, s2)).containsExactlyInAnyOrder(QuoteStatus.ACCEPTED, QuoteStatus.REJECTED);
    }

    @Test
    void providerCanWithdrawQuoteAndCustomerCanCancelOpenRequest() throws Exception {
        String suffix = UUID.randomUUID().toString().substring(0, 8);
        String customerToken = registerAndGetToken("Cancel Customer", "cancel-c-" + suffix + "@example.test", "CUSTOMER");
        String p1Token = registerAndGetToken("P1", "cancel-p1-" + suffix + "@example.test", "PROVIDER");
        String p2Token = registerAndGetToken("P2", "cancel-p2-" + suffix + "@example.test", "PROVIDER");

        String reqBody = mockMvc.perform(post("/api/requests")
                        .header(HttpHeaders.AUTHORIZATION, bearer(customerToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "title": "Paint hallway",
                                  "description": "Repaint north wall",
                                  "category": "Painting",
                                  "area": "West",
                                  "exactAddress": "7 Oak Lane",
                                  "preferredDate": "2027-01-05"
                                }
                                """))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        Long requestId = JsonPath.<Number>read(reqBody, "$.id").longValue();

        Long q1 = submitQuoteAndGetId(requestId, p1Token, "300.00");
        Long q2 = submitQuoteAndGetId(requestId, p2Token, "320.00");

        mockMvc.perform(post("/api/quotes/{id}/withdraw", q1)
                        .header(HttpHeaders.AUTHORIZATION, bearer(p1Token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("WITHDRAWN"));

        mockMvc.perform(post("/api/requests/{id}/cancel", requestId)
                        .header(HttpHeaders.AUTHORIZATION, bearer(customerToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CANCELLED"));

        assertThat(quoteRepository.findById(q2).orElseThrow().getStatus()).isEqualTo(QuoteStatus.REJECTED);
    }

    private String registerAndGetToken(String name, String email, String role) throws Exception {
        String body = mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "%s",
                                  "email": "%s",
                                  "password": "password123",
                                  "role": "%s"
                                }
                                """.formatted(name, email, role)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return JsonPath.read(body, "$.token");
    }

    private Long submitQuoteAndGetId(Long requestId, String providerToken, String price) throws Exception {
        String body = mockMvc.perform(post("/api/requests/{id}/quotes", requestId)
                        .header(HttpHeaders.AUTHORIZATION, bearer(providerToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "price": %s,
                                  "proposedDate": "2026-12-29"
                                }
                                """.formatted(price)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return JsonPath.<Number>read(body, "$.id").longValue();
    }

    private String bearer(String token) {
        return "Bearer " + token;
    }
}

