package in.ledger;

import in.ledger.LedgerService.*;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import jakarta.validation.Valid;
import java.security.Principal;
import java.time.LocalDate;
import java.util.*;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api")
@SecurityRequirement(name = "bearerAuth")
class LedgerController {
  private final LedgerService service;

  LedgerController(LedgerService s) {
    service = s;
  }

  private Long uid(Principal p) {
    return Long.valueOf(p.getName());
  }

  @GetMapping("/categories")
  List<Cat> categories(Principal p, @RequestParam(required = false) String type) {
    return service.cats(uid(p), type);
  }

  @PostMapping("/categories")
  @ResponseStatus(HttpStatus.CREATED)
  Cat createCategory(Principal p, @Valid @RequestBody CatInput input) {
    return service.saveCategory(uid(p), null, input);
  }

  @PutMapping("/categories/{id}")
  Cat rename(Principal p, @PathVariable Long id, @Valid @RequestBody CatInput input) {
    return service.saveCategory(uid(p), id, input);
  }

  @DeleteMapping("/categories/{id}")
  @ResponseStatus(HttpStatus.NO_CONTENT)
  void deleteCategory(Principal p, @PathVariable Long id) {
    service.removeCategory(uid(p), id);
  }

  @GetMapping("/transactions")
  @Operation(
      summary = "Filter your transactions by inclusive dates, category, type and search text")
  List<Row> transactions(
      Principal p,
      @RequestParam(required = false) LocalDate from,
      @RequestParam(required = false) LocalDate to,
      @RequestParam(required = false) Long categoryId,
      @RequestParam(required = false) String type,
      @RequestParam(defaultValue = "") String q,
      @RequestParam(defaultValue = "newest") String sort) {
    return service.list(uid(p), from, to, categoryId, type, q, sort);
  }

  @GetMapping("/transactions/{id}")
  Row get(Principal p, @PathVariable Long id) {
    return service.get(uid(p), id);
  }

  @PostMapping("/transactions")
  @ResponseStatus(HttpStatus.CREATED)
  Row add(Principal p, @Valid @RequestBody Input input) {
    return service.save(uid(p), null, input);
  }

  @PutMapping("/transactions/{id}")
  Row edit(Principal p, @PathVariable Long id, @Valid @RequestBody Input input) {
    return service.save(uid(p), id, input);
  }

  @DeleteMapping("/transactions/{id}")
  @ResponseStatus(HttpStatus.NO_CONTENT)
  void delete(Principal p, @PathVariable Long id) {
    service.remove(uid(p), id);
  }

  @GetMapping("/budgets")
  Optional<Cap> budget(Principal p, @RequestParam int year, @RequestParam int month) {
    return service.findBudget(uid(p), year, month).map(service::map);
  }

  @PutMapping("/budgets/{year}/{month}")
  ResponseEntity<Cap> saveLimit(
      Principal p,
      @PathVariable int year,
      @PathVariable int month,
      @Valid @RequestBody Limit input) {
    boolean create = service.findBudget(uid(p), year, month).isEmpty();
    return ResponseEntity.status(create ? 201 : 200)
        .body(service.setBudget(uid(p), year, month, input));
  }

  @DeleteMapping("/budgets/{year}/{month}")
  @ResponseStatus(HttpStatus.NO_CONTENT)
  void deleteLimit(Principal p, @PathVariable int year, @PathVariable int month) {
    service.clearBudget(uid(p), year, month);
  }

  @GetMapping("/summary")
  @Operation(summary = "Calculate calendar month income, spending, balance and budget remaining")
  Summary summary(Principal p, @RequestParam int year, @RequestParam int month) {
    return service.summary(uid(p), year, month);
  }
}
