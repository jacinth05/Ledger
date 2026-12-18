package in.ledger;

import static in.ledger.Errors.*;

import jakarta.validation.constraints.*;
import java.math.*;
import java.time.*;
import java.util.*;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
class LedgerService {
  record CatInput(
      @NotBlank @Size(max = 60) String name,
      @NotNull @Pattern(regexp = "INCOME|EXPENSE") String type) {}

  record Cat(Long id, String name, String type) {}

  record Input(
      @NotNull Long categoryId,
      @NotNull @Pattern(regexp = "INCOME|EXPENSE") String type,
      @NotNull @DecimalMin("0.01") @Digits(integer = 10, fraction = 2) BigDecimal amount,
      @NotNull LocalDate transactionDate,
      @Size(max = 255) String description) {}

  record Row(
      Long id,
      Long categoryId,
      String category,
      String type,
      String amount,
      LocalDate transactionDate,
      String description) {}

  record Limit(
      @NotNull @DecimalMin("0.01") @Digits(integer = 10, fraction = 2) BigDecimal amountLimit) {}

  record Cap(Long id, int year, int month, String amountLimit) {}

  record Summary(
      String income,
      String expenses,
      String balance,
      String limit,
      String remaining,
      String status,
      Map<String, String> breakdown) {}

  private final Entries entries;
  private final Categories categories;
  private final Budgets budgets;

  LedgerService(Entries entries, Categories categories, Budgets budgets) {
    this.entries = entries;
    this.categories = categories;
    this.budgets = budgets;
  }

  static String money(BigDecimal v) {
    return v.setScale(2, RoundingMode.UNNECESSARY).toPlainString();
  }

  static YearMonth period(int year, int month) {
    if (year < 1900 || year > 9999) throw bad("Use a year between 1900 and 9999");
    return YearMonth.of(year, month);
  }

  Category category(Long uid, Long id) {
    return categories.findByIdAndUserId(id, uid).orElseThrow(Errors::missing);
  }

  Cat map(Category c) {
    return new Cat(c.id, c.name, c.kind);
  }

  List<Cat> cats(Long uid, String type) {
    return categories.findByUserIdOrderByName(uid).stream()
        .filter(c -> type == null || type.equals(c.kind))
        .map(this::map)
        .toList();
  }

  Cat saveCategory(Long uid, Long id, CatInput input) {
    Category c = id == null ? new Category() : category(uid, id);
    if (id != null && !c.kind.equals(input.type()) && entries.existsByUserIdAndCategoryId(uid, id))
      throw conflict("A category in use cannot change type");
    String name = input.name().strip();
    if (categories.existsByUserIdAndKindAndNameIgnoreCaseAndIdNot(
        uid, input.type(), name, id == null ? -1L : id))
      throw conflict("That category already exists");
    c.name = name;
    c.kind = input.type();
    c.userId = uid;
    return map(categories.save(c));
  }

  void removeCategory(Long uid, Long id) {
    Category c = category(uid, id);
    if (entries.existsByUserIdAndCategoryId(uid, id))
      throw conflict("Move the transactions in this category before deleting it");
    categories.delete(c);
  }

  Entry entry(Long uid, Long id) {
    return entries.findByIdAndUserId(id, uid).orElseThrow(Errors::missing);
  }

  Row map(Entry e, String category) {
    return new Row(
        e.id, e.categoryId, category, e.kind, money(e.amount), e.transactionDate, e.description);
  }

  Row get(Long uid, Long id) {
    Entry e = entry(uid, id);
    return map(e, category(uid, e.categoryId).name);
  }

  Row save(Long uid, Long id, Input input) {
    Entry e = id == null ? new Entry() : entry(uid, id);
    Category c = category(uid, input.categoryId());
    if (!input.type().equals(c.kind)) throw bad("Choose a matching category");
    period(input.transactionDate().getYear(), input.transactionDate().getMonthValue());
    e.userId = uid;
    e.categoryId = c.id;
    e.kind = c.kind;
    e.amount = input.amount();
    e.transactionDate = input.transactionDate();
    e.description = Objects.toString(input.description(), "").strip();
    return map(entries.save(e), c.name);
  }

  void remove(Long uid, Long id) {
    entries.delete(entry(uid, id));
  }

  List<Row> list(
      Long uid, LocalDate from, LocalDate to, Long categoryId, String type, String q, String sort) {
    if (from == null) from = LocalDate.of(1900, 1, 1);
    if (to == null) to = LocalDate.of(9999, 12, 31);
    if (from.isAfter(to)) throw bad("Start date must be on or before end date");
    if (type != null && !Set.of("EXPENSE", "INCOME").contains(type)) throw bad("Invalid type");
    Map<Long, String> names =
        cats(uid, null).stream().collect(Collectors.toMap(Cat::id, Cat::name));
    if (categoryId != null && !names.containsKey(categoryId)) throw missing();
    Comparator<Entry> date = Comparator.comparing(e -> e.transactionDate);
    Comparator<Entry> value = Comparator.comparing(e -> e.amount);
    Comparator<Entry> order =
        switch (sort) {
          case "oldest" -> date;
          case "newest" -> date.reversed();
          case "highest" -> value.reversed();
          case "lowest" -> value;
          default -> throw bad("Unknown sort order");
        };
    String term = q.strip().toLowerCase(Locale.ROOT);
    return entries.findByUserIdAndTransactionDateBetween(uid, from, to).stream()
        .filter(e -> categoryId == null || categoryId.equals(e.categoryId))
        .filter(e -> type == null || type.equals(e.kind))
        .filter(
            e ->
                (e.description + " " + names.get(e.categoryId))
                    .toLowerCase(Locale.ROOT)
                    .contains(term))
        .sorted(order.thenComparing(e -> e.id, Comparator.reverseOrder()))
        .map(e -> map(e, names.get(e.categoryId)))
        .toList();
  }

  Optional<Budget> findBudget(Long uid, int year, int month) {
    period(year, month);
    return budgets.findByUserIdAndBudgetYearAndBudgetMonth(uid, year, month);
  }

  Cap map(Budget b) {
    return new Cap(b.id, b.budgetYear, b.budgetMonth, money(b.amountLimit));
  }

  Cap setBudget(Long uid, int year, int month, Limit input) {
    Budget b = findBudget(uid, year, month).orElseGet(Budget::new);
    b.userId = uid;
    b.budgetYear = year;
    b.budgetMonth = month;
    b.amountLimit = input.amountLimit();
    return map(budgets.save(b));
  }

  void clearBudget(Long uid, int year, int month) {
    budgets.delete(findBudget(uid, year, month).orElseThrow(Errors::missing));
  }

  Summary summary(Long uid, int year, int month) {
    YearMonth ym = period(year, month);
    BigDecimal cap = findBudget(uid, year, month).map(b -> b.amountLimit).orElse(null);
    return calculate(list(uid, ym.atDay(1), ym.atEndOfMonth(), null, null, "", "newest"), cap);
  }

  static Summary calculate(List<Row> rows, BigDecimal cap) {
    BigDecimal income = BigDecimal.ZERO, spent = BigDecimal.ZERO;
    Map<String, BigDecimal> totals = new TreeMap<>();
    for (Row r : rows) {
      BigDecimal amount = new BigDecimal(r.amount());
      if ("INCOME".equals(r.type())) income = income.add(amount);
      else {
        spent = spent.add(amount);
        totals.merge(r.category(), amount, BigDecimal::add);
      }
    }
    Map<String, String> groups = new LinkedHashMap<>();
    totals.entrySet().stream()
        .sorted(Map.Entry.<String, BigDecimal>comparingByValue().reversed())
        .forEach(pair -> groups.put(pair.getKey(), money(pair.getValue())));
    String status =
        cap == null
            ? "NO_BUDGET"
            : spent.compareTo(cap) > 0 ? "OVER" : spent.compareTo(cap) == 0 ? "REACHED" : "WITHIN";
    return new Summary(
        money(income),
        money(spent),
        money(income.subtract(spent)),
        cap == null ? null : money(cap),
        cap == null ? null : money(cap.subtract(spent)),
        status,
        groups);
  }
}
