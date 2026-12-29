package dev.ranaut;

import java.util.*;
import org.springframework.boot.*;
import org.springframework.boot.autoconfigure.*;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;

@SpringBootApplication
@RestController
public class Engine {
  public static void main(String[] args) {
    SpringApplication.run(Engine.class, args);
  }

  @ExceptionHandler({IllegalArgumentException.class, ArithmeticException.class})
  @ResponseStatus(HttpStatus.BAD_REQUEST)
  public Map<String, String> invalid() {
    return Map.of("error", "Invalid request");
  }

  public record Event(
      String id, String order, String action, long time, long generation, long qty, long ttl) {}

  public record Request(long stock, long at, List<Event> events) {}

  public record Report(long available, long held, long sold, List<String> rejected) {}

  private record Hold(String order, long gen, long qty, long expiry) {}

  static void check(boolean v) {
    if (!v) throw new IllegalArgumentException();
  }

  @PostMapping("/evaluate")
  public Report evaluate(@RequestBody Request r) {
    check(r.stock >= 0 && r.at >= 0 && r.events != null);
    long free = r.stock, sold = 0, now = 0;
    var active = new HashMap<String, Hold>();
    var epochs = new HashMap<String, Long>();
    var log = new HashMap<String, Event>();
    var rejected = new ArrayList<String>();
    var heap = new PriorityQueue<Hold>(Comparator.comparingLong(Hold::expiry));
    for (int i = 0; i <= r.events.size(); i++) {
      boolean end = i == r.events.size();
      Event e = end ? null : r.events.get(i);
      if (!end) {
        check(
            e != null
                && e.id != null
                && !e.id.isBlank()
                && e.order != null
                && !e.order.isBlank()
                && e.action != null
                && e.generation > 0);
        Event before = log.putIfAbsent(e.id, e);
        if (before != null) {
          check(before.equals(e));
          continue;
        }
      }
      long t = end ? r.at : e.time;
      check(t >= now);
      now = t;
      while (!heap.isEmpty() && heap.peek().expiry <= now) {
        Hold old = heap.remove();
        if (active.remove(old.order, old)) free += old.qty;
      }
      if (end) break;
      Hold h = active.get(e.order);
      switch (e.action) {
        case "HOLD" -> {
          check(e.qty > 0 && e.ttl > 0);
          if (h != null || e.qty > free || e.generation <= epochs.getOrDefault(e.order, 0L)) {
            rejected.add(e.id);
            continue;
          }
          var n = new Hold(e.order, e.generation, e.qty, Math.addExact(now, e.ttl));
          epochs.put(e.order, e.generation);
          free -= e.qty;
          active.put(e.order, n);
          heap.add(n);
        }
        case "COMMIT", "CANCEL" -> {
          if (h == null || h.gen != e.generation) {
            rejected.add(e.id);
            continue;
          }
          active.remove(e.order);
          if (e.action.equals("COMMIT")) sold += h.qty;
          else free += h.qty;
        }
        default -> throw new IllegalArgumentException();
      }
    }
    return new Report(free, r.stock - free - sold, sold, rejected);
  }
}
