package in.ledger;

import jakarta.persistence.LockModeType;
import java.time.LocalDate;
import java.util.*;
import org.springframework.data.jpa.repository.*;

interface Accounts extends JpaRepository<Account, Long> {
  Optional<Account> findByEmail(String email);
}

interface Sessions extends JpaRepository<SessionToken, Long> {
  @Lock(LockModeType.PESSIMISTIC_WRITE)
  Optional<SessionToken> findByTokenHash(String hash);

  @Modifying
  @Query("delete from SessionToken t where t.expiresAt < ?1")
  void removeExpired(long now);
}

interface Categories extends JpaRepository<Category, Long> {
  List<Category> findByUserIdOrderByName(Long uid);

  Optional<Category> findByIdAndUserId(Long id, Long uid);

  boolean existsByUserIdAndKindAndNameIgnoreCaseAndIdNot(
      Long uid, String type, String name, Long id);
}

interface Entries extends JpaRepository<Entry, Long> {
  Optional<Entry> findByIdAndUserId(Long id, Long uid);

  boolean existsByUserIdAndCategoryId(Long uid, Long cid);

  List<Entry> findByUserIdAndTransactionDateBetween(Long uid, LocalDate start, LocalDate end);
}

interface Budgets extends JpaRepository<Budget, Long> {
  Optional<Budget> findByUserIdAndBudgetYearAndBudgetMonth(Long uid, int year, int month);
}
