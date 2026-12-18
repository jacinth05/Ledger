package in.ledger;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import com.fasterxml.jackson.databind.*;
import jakarta.servlet.http.Cookie;
import java.math.BigDecimal;
import java.util.*;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.*;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

@SpringBootTest(
    properties = {
      "spring.datasource.url=jdbc:h2:mem:ledger;MODE=MySQL;DATABASE_TO_LOWER=TRUE",
      "spring.datasource.username=sa",
      "spring.datasource.password="
    })
@AutoConfigureMockMvc
class LedgerTests {
  @Autowired MockMvc mvc;
  @Autowired ObjectMapper json;
  private String token;
  private Cookie cookie;

  String credentials(String email) {
    return "{\"email\":\"" + email + "\",\"password\":\"Testing-1234\"}";
  }

  JsonNode call(MockHttpServletRequestBuilder b, int status) throws Exception {
    if (token != null) b.header("Authorization", "Bearer " + token);
    var r =
        mvc.perform(b.contentType("application/json"))
            .andExpect(status().is(status))
            .andReturn()
            .getResponse();
    if (r.getCookie("ledger_refresh") != null) cookie = r.getCookie("ledger_refresh");
    return json.readTree(r.getContentAsString());
  }

  void signup(String email) throws Exception {
    token = null;
    String body = credentials(email).replace("{", "{\"name\":\"Test\",");
    assertFalse(
        call(post("/api/auth/register").with(csrf()).content(body), 201).has("passwordHash"));
    call(post("/api/auth/register").with(csrf()).content(body), 409);
    token =
        call(post("/api/auth/login").with(csrf()).content(credentials(email)), 200)
            .get("accessToken")
            .asText();
  }

  @Test
  void ownershipAndTotals() throws Exception {
    call(get("/api/transactions"), 401);
    signup("one@example.org");
    var cats = call(get("/api/categories?type=EXPENSE"), 200);
    long id = cats.get(0).get("id").asLong();
    String data =
        "{\"type\":\"EXPENSE\",\"categoryId\":"
            + id
            + ",\"amount\":\"14.79\",\"transactionDate\":\"2026-02-28\"}";
    String url = "/api/transactions";
    call(post(url).content(data.replace("14.79", "0")), 400);
    call(post(url).content(data.replace("EXPENSE", "INCOME")), 400);
    String row = url + "/" + call(post(url).content(data), 201).get("id").asLong();
    call(delete("/api/categories/" + id), 409);
    call(put(row).content(data.replace("14.79", "42.99")), 200);
    assertEquals(1, call(get(url + "?from=2026-02-28&to=2026-02-28&categoryId=" + id), 200).size());
    assertEquals(0, call(get(url + "?from=2026-03-01"), 200).size());
    call(put("/api/budgets/2026/2").content("{\"amountLimit\":40}"), 201);
    assertEquals(
        "-2.99", call(get("/api/summary?year=2026&month=2"), 200).get("remaining").asText());
    String original = token;
    signup("two@example.org");
    call(get(row), 404);
    call(put(row).content(data), 404);
    call(delete(row), 404);
    call(post(url).content(data), 404);
    assertEquals(0, call(get(url), 200).size());
    token = original;
    call(delete(row), 204);
    call(delete("/api/categories/" + id), 204);
  }

  @Test
  void sessionRotation() throws Exception {
    call(post("/api/auth/login").content(credentials("no@example.org")), 403);
    call(post("/api/auth/login").with(csrf()).content(credentials("no@example.org")), 401);
    signup("three@example.org");
    token = null;
    Cookie old = cookie;
    call(post("/api/auth/refresh").cookie(old).with(csrf()), 200);
    Cookie next = cookie;
    call(post("/api/auth/refresh").cookie(old).with(csrf()), 401);
    call(post("/api/auth/logout").cookie(next).with(csrf()), 204);
    call(post("/api/auth/refresh").cookie(next).with(csrf()), 401);
  }

  @Test
  void exactDecimalTotals() {
    var rows =
        List.of(
            new LedgerService.Row(1L, 2L, "Salary", "INCOME", "30000.00", null, ""),
            new LedgerService.Row(2L, 3L, "Food", "EXPENSE", "2000.00", null, ""),
            new LedgerService.Row(3L, 4L, "Transport", "EXPENSE", "1000.00", null, ""));
    var result = LedgerService.calculate(rows, new BigDecimal("5000.00"));
    assertEquals("27000.00", result.balance());
    assertEquals("2000.00", result.remaining());
    assertEquals("0.00", LedgerService.calculate(List.of(), null).expenses());
  }
}
