package dev.ranaut;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import java.util.*;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
class EngineTest {
  @Autowired MockMvc mvc;
  @Autowired Engine engine;

  @Test
  void endpoint() throws Exception {
    mvc.perform(
            post("/evaluate")
                .contentType("application/json")
                .content(
                    "{\"stock\":2,\"at\":5,\"events\":[{\"id\":\"one\",\"order\":\"a\",\"action\":\"HOLD\",\"time\":1,\"generation\":1,\"qty\":2,\"ttl\":4}]}"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.available").value(2));
    mvc.perform(post("/evaluate").contentType("application/json").content("[]"))
        .andExpect(status().isBadRequest());
  }

  @Test
  void fence() {
    var h = new Engine.Event("a", "x", "HOLD", 0, 1, 1, 5);
    var c = new Engine.Event("b", "x", "CANCEL", 1, 1, 0, 0);
    var h2 = new Engine.Event("c", "x", "HOLD", 2, 2, 1, 7);
    var old = new Engine.Event("d", "x", "COMMIT", 5, 1, 0, 0);
    var result = engine.evaluate(new Engine.Request(1, 5, List.of(h, h, c, h2, old)));
    assertEquals(1, result.held());
    assertEquals(List.of("d"), result.rejected());
    assertEquals(1, engine.evaluate(new Engine.Request(1, 9, List.of(h, c, h2))).available());
  }

  @Test
  void rejectBlankOrderKeysBeforeReservingStock() {
    for (String order : List.of("", " ", "  ")) {
      var hold = new Engine.Event("request", order, "HOLD", 0, 1, 1, 5);
      var request = new Engine.Request(1, 0, List.of(hold));
      assertThrows(IllegalArgumentException.class, () -> engine.evaluate(request));
    }
  }
}
