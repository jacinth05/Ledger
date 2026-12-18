package in.ledger;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDate;

// Internal persistence models. Controllers return only response records.
@MappedSuperclass
abstract class Identified {
  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  Long id;
}

@Entity
@Table(name = "users")
class Account extends Identified {
  String name, email, passwordHash;
  String userRole = "USER";
}

@Entity
@Table(name = "categories")
class Category extends Identified {
  Long userId;
  String name, kind;
}

@Entity
@Table(name = "transactions")
class Entry extends Identified {
  Long userId, categoryId;
  String kind, description;

  @Column(precision = 12, scale = 2)
  BigDecimal amount;

  LocalDate transactionDate;
}

@Entity
@Table(name = "budgets")
class Budget extends Identified {
  Long userId;
  int budgetYear, budgetMonth;

  @Column(precision = 12, scale = 2)
  BigDecimal amountLimit;
}

@Entity
@Table(name = "refresh_tokens")
class SessionToken extends Identified {
  Long userId;
  String tokenHash;
  long expiresAt;
}
