package in.ledger;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

@Controller
class WebRoutes {
  @GetMapping({
    "/login",
    "/register",
    "/transactions",
    "/transactions/new",
    "/transactions/{id}/edit",
    "/categories",
    "/budgets"
  })
  String app() {
    return "forward:/index.html";
  }
}
