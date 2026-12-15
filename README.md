# inventorybraid

Reconcile expiring inventory holds using fencing generations.

Replay a time-ordered stock history with unique request IDs and per-order fencing generations. A priority queue expires old reservations before each command. Stale expiry entries cannot release a replacement hold. Record rejected transitions without changing the stock balance.

## Run the checks

Use JDK 21 and Maven 3.9. From the repository root run the same checks as CI.

```sh
bash verify.sh
```

## HTTP example

Start the local service with `mvn spring-boot:run`. In a second terminal run the following command.

```sh
curl -H "Content-Type: application/json" --data-binary @example.json http://localhost:8080/evaluate
```

The sample returns `available` equal to `2`.

## Executable example

[Source](src/main/java/dev/ranaut/Engine.java) · [Full test suite](src/test/java/dev/ranaut/EngineTest.java) · [Design decision](docs/design.md)

Expire and replace a reservation, then attempt to use an earlier generation. Inspect availability after rejected commands. The following example is the full contents of `src/test/java/dev/ranaut/EngineTest.java`.

```java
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
}
```

## Limits

A single-SKU deterministic model. Concurrent callers must serialize commands in a durable journal first. Time is integer-valued and expiration wins at an exact boundary.

## Further work

Rebalance warehouses. See [contribution notes](CONTRIBUTING.md) and [license](LICENSE).
