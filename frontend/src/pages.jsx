import React, {
  useEffect,
  useMemo,
  useRef,
  useState,
  useCallback,
} from "react";
import {
  Link,
  useOutletContext,
  useNavigate,
  useParams,
} from "react-router-dom";
import {
  ArrowDownLeft,
  ArrowUpRight,
  Wallet,
  Plus,
  ChevronLeft,
  ChevronRight,
  CalendarDays,
  Trash2,
  Pencil,
  ArrowLeft,
  Receipt,
  ArrowRight,
  ChartPie,
} from "lucide-react";
import { api, message } from "./api";
import { money, day, today, range, shift } from "./format";
const colors = [
  "#14735a",
  "#edad58",
  "#9a8ad3",
  "#de7857",
  "#77b5d9",
  "#adc687",
  "#5785b0",
];
function useLoad(url) {
  const [state, set] = useState({}),
    [rev, bump] = useState(0);
  const reload = useCallback(() => bump((v) => v + 1), []);
  useEffect(() => {
    const ctrl = new AbortController();
    api
      .get(url, { signal: ctrl.signal })
      .then((r) => {
        if (!ctrl.signal.aborted) set({ url, data: r.data });
      })
      .catch((e) => {
        if (!ctrl.signal.aborted) set({ url, error: message(e) });
      });
    return () => ctrl.abort();
  }, [url, rev]);
  const waiting = state.url !== url;
  return [
    waiting ? null : state.data,
    reload,
    waiting ? (
      <p>Loading…</p>
    ) : state.error ? (
      <p role="alert">
        {state.error} <button onClick={reload}>Retry</button>
      </p>
    ) : null,
  ];
}
function useTransactions(params) {
  const query = new URLSearchParams(
    Object.entries(params).filter(([, v]) => v),
  ).toString();
  return useLoad("/transactions?" + query);
}
function Header({ title, children }) {
  return (
    <header>
      <h1>{title}</h1>
      <div className="actions">{children}</div>
    </header>
  );
}
function Month() {
  const { month, setMonth } = useOutletContext();
  return (
    <div className="month">
      <button
        className="icon"
        aria-label="Previous month"
        disabled={month === "1900-01"}
        onClick={() => setMonth(shift(month, -1))}
      >
        <ChevronLeft />
      </button>
      <label>
        <CalendarDays />
        {new Date(month + "-01T12:00:00").toLocaleDateString("en-IN", {
          month: "short",
          year: "numeric",
        })}
        <input
          aria-label="Choose month"
          type="month"
          value={month}
          min="1900-01"
          max="9999-12"
          onChange={(e) => {
            if (e.target.value && e.target.validity.valid)
              setMonth(e.target.value);
          }}
        />
      </label>
      <button
        aria-label="Next month"
        className="icon"
        disabled={month === "9999-12"}
        onClick={() => setMonth(shift(month, 1))}
      >
        <ChevronRight />
      </button>
    </div>
  );
}
function Add() {
  return (
    <Link className="primary" to="/transactions/new">
      <Plus />
      Add transaction
    </Link>
  );
}
function useSummary() {
  const { month } = useOutletContext();
  const [y, m] = month.split("-");
  return useLoad("/summary?year=" + y + "&month=" + m);
}
function Progress({ s, edit = true }) {
  const pct = s.limit ? (100 * Number(s.expenses)) / Number(s.limit) : 0;
  return (
    <div className="panel progress">
      <div className="between">
        <h2>Monthly budget</h2>
        {edit && (
          <Link to="/budgets">
            {s.limit ? "Edit limit" : "Set limit"} <ArrowRight />
          </Link>
        )}
      </div>
      {s.limit ? (
        <>
          <div className="amount">
            {money(s.expenses)} <small>of {money(s.limit)}</small>
          </div>
          <div className="track">
            <div
              style={{
                width: Math.min(100, pct) + "%",
                background: s.status === "OVER" ? "#bf472c" : undefined,
              }}
            />
          </div>
          <div className="between">
            <span className={s.status === "OVER" ? "red" : ""}>
              {s.status === "OVER"
                ? money(-Number(s.remaining)) + " over budget"
                : s.status === "REACHED"
                  ? "Limit reached"
                  : money(s.remaining) + " left"}
            </span>
            <b>{Number(pct.toFixed(1))}%</b>
          </div>
        </>
      ) : (
        <div className="empty">
          <ChartPie />
          <p>No spending limit for this month.</p>
        </div>
      )}
    </div>
  );
}
function Breakdown({ s }) {
  const items = useMemo(
    () =>
      Object.entries(s.breakdown).sort((a, b) => Number(b[1]) - Number(a[1])),
    [s],
  );
  let start = 0;
  const stops = items.map(([, n], i) => {
    let end = start + (Number(n) / Number(s.expenses)) * 100;
    let stop = colors[i % colors.length] + " " + start + "% " + end + "%";
    start = end;
    return stop;
  });
  return (
    <div className="panel">
      <h2>Spending by category</h2>
      <div className="chart">
        <div
          className="ring"
          aria-hidden="true"
          style={{
            background: items.length
              ? "conic-gradient(" + stops.join(",") + ")"
              : "#e9eeeb",
          }}
        >
          <div>
            <b>{items.length}</b>
            <small>{items.length === 1 ? "Category" : "Categories"}</small>
          </div>
        </div>
        <div className="legend">
          {items.length ? (
            items.map(([name, value], i) => (
              <div key={name}>
                <i style={{ background: colors[i % colors.length] }} />
                {name}
                <b>{money(value)}</b>
              </div>
            ))
          ) : (
            <p>No expenses recorded yet.</p>
          )}
        </div>
      </div>
    </div>
  );
}
function Rows({ rows, reload }) {
  const [error, fail] = useState("");
  async function remove(id) {
    if (!confirm("Delete this transaction?")) return;
    try {
      await api.delete("/transactions/" + id);
      fail("");
      reload();
    } catch (e) {
      fail(message(e));
    }
  }
  if (!rows.length)
    return (
      <div className="empty">
        <Receipt />
        <h3>No transactions here</h3>
        <Link to="/transactions/new">Record a transaction</Link>
      </div>
    );
  return (
    <>
      {error && <p role="alert">{error}</p>}
      <div className="table">
        <table>
          <thead>
            <tr>
              <th>Transaction</th>
              <th>Date</th>
              <th>Category</th>
              <th>Amount</th>
              <th aria-label="Actions" />
            </tr>
          </thead>
          <tbody>
            {rows.map((r) => (
              <tr key={r.id}>
                <td>
                  <div className="desc">
                    <span className={"symbol " + r.type}>
                      {r.type === "INCOME" ? (
                        <ArrowDownLeft />
                      ) : (
                        <ArrowUpRight />
                      )}
                    </span>
                    <div>
                      {r.description || r.category}
                      <small>
                        {r.type === "INCOME" ? "Income" : "Expense"}
                      </small>
                    </div>
                  </div>
                </td>
                <td>{day(r.transactionDate)}</td>
                <td>
                  <span className="pill">{r.category}</span>
                </td>
                <td className={r.type === "INCOME" ? "green" : ""}>
                  {r.type === "INCOME" ? "+" : "−"}
                  {money(r.amount)}
                </td>
                <td>
                  <div className="actions">
                    <Link
                      className="icon"
                      aria-label="Edit transaction"
                      to={"/transactions/" + r.id + "/edit"}
                    >
                      <Pencil />
                    </Link>
                    {reload && (
                      <button
                        className="icon"
                        aria-label="Delete transaction"
                        onClick={() => remove(r.id)}
                      >
                        <Trash2 />
                      </button>
                    )}
                  </div>
                </td>
              </tr>
            ))}
          </tbody>
        </table>
      </div>
    </>
  );
}
export function Dashboard() {
  const { month } = useOutletContext();
  const [s, , status] = useSummary();
  const [rows, , load] = useTransactions(range(month));
  return (
    <>
      <Header title="Overview">
        <Month />
        <Add />
      </Header>
      {status}
      {s && (
        <>
          <div className="stats">
            {[
              ["Net balance", s.balance, Wallet],
              ["Income", s.income, ArrowDownLeft],
              ["Expenses", s.expenses, ArrowUpRight],
            ].map(([title, value, Icon]) => (
              <div className="panel" key={title}>
                <div className="caption">
                  <span className="symbol">
                    <Icon />
                  </span>
                  {title}
                </div>
                <div className="amount">{money(value)}</div>
              </div>
            ))}
          </div>
          <div className="split">
            <Breakdown s={s} />
            <Progress s={s} />
          </div>
        </>
      )}
      <section className="panel">
        <div className="between">
          <h2>Recent transactions</h2>
          <Link to="/transactions">
            View all <ArrowRight />
          </Link>
        </div>
        {load}
        {rows && <Rows rows={rows.slice(0, 5)} />}
      </section>
    </>
  );
}
function Types() {
  return (
    <>
      <option value="EXPENSE">Expense</option>
      <option value="INCOME">Income</option>
    </>
  );
}
export function Transactions() {
  const { month } = useOutletContext();
  const [filters, set] = useState(() => range(month));
  const [rows, reload, load] = useTransactions(filters),
    [cats, , status] = useLoad("/categories");
  const field = (k) => ({
    value: filters[k] || "",
    onChange: (e) => set({ ...filters, [k]: e.target.value }),
  });
  return (
    <>
      <Header title="Transactions">
        <Add />
      </Header>
      <div className="panel filters">
        <label>
          Search
          <input
            type="search"
            placeholder="Description or category"
            {...field("q")}
          />
        </label>
        <label>
          From
          <input type="date" {...field("from")} />
        </label>
        <label>
          To
          <input type="date" {...field("to")} />
        </label>
        <label>
          Category
          <select {...field("categoryId")}>
            <option value="">All categories</option>
            {cats?.map((c) => (
              <option key={c.id} value={c.id}>
                {c.name} · {c.type.toLowerCase()}
              </option>
            ))}
          </select>
        </label>
        <label>
          Type
          <select {...field("type")}>
            <option value="">All types</option>
            <Types />
          </select>
        </label>
        <label>
          Sort
          <select
            value={filters.sort || "newest"}
            onChange={field("sort").onChange}
          >
            <option value="newest">Newest first</option>
            <option value="oldest">Oldest first</option>
            <option value="highest">Highest amount</option>
            <option value="lowest">Lowest amount</option>
          </select>
        </label>
        <button onClick={() => set({})}>Clear filters</button>
      </div>
      <section className="panel">
        {status}
        {load}
        {rows && (
          <>
            <h2>
              {rows.length} transaction{rows.length !== 1 ? "s" : ""}
            </h2>
            <Rows rows={rows} reload={reload} />
          </>
        )}
      </section>
    </>
  );
}
function Amount({ value, label = "Amount (₹)" }) {
  return (
    <label>
      {label}
      <input
        type="number"
        min="0.01"
        max="9999999999.99"
        required
        step="0.01"
        name="amount"
        defaultValue={value}
        placeholder="0.00"
      />
    </label>
  );
}
export function Edit() {
  const { id } = useParams();
  const [cats, , status] = useLoad("/categories");
  return (
    <>
      <Header title={id ? "Edit transaction" : "Add transaction"} />
      {status}
      {cats &&
        (id ? <Existing id={id} cats={cats} /> : <EntryForm cats={cats} />)}
    </>
  );
}
function Existing({ id, cats }) {
  const [entry, , status] = useLoad("/transactions/" + id);
  return status || <EntryForm cats={cats} entry={entry} />;
}
function EntryForm({ cats, entry }) {
  const { month, setMonth } = useOutletContext(),
    navigate = useNavigate();
  const [type, setType] = useState(entry?.type || "EXPENSE"),
    [error, fail] = useState(""),
    [busy, wait] = useState(false);
  const choices = cats.filter((c) => c.type === type);
  async function save(e) {
    e.preventDefault();
    const body = Object.fromEntries(new FormData(e.currentTarget));
    body.type = type;
    body.categoryId = Number(body.categoryId);
    wait(true);
    try {
      if (entry) await api.put("/transactions/" + entry.id, body);
      else await api.post("/transactions", body);
      setMonth(body.transactionDate.slice(0, 7));
      navigate("/transactions");
    } catch (e) {
      fail(message(e));
      wait(false);
    }
  }
  return (
    <form className="panel editor" onSubmit={save}>
      <div className="toggle">
        {["EXPENSE", "INCOME"].map((t) => (
          <button
            type="button"
            key={t}
            aria-pressed={type === t}
            onClick={() => setType(t)}
          >
            {t === "EXPENSE" ? "Expense" : "Income"}
          </button>
        ))}
      </div>
      <div className="fields">
        <Amount value={entry?.amount} />
        <label>
          Date
          <input
            name="transactionDate"
            type="date"
            min="1900-01-01"
            max="9999-12-31"
            required
            defaultValue={
              entry?.transactionDate ||
              (month === today().slice(0, 7) ? today() : month + "-01")
            }
          />
        </label>
      </div>
      <label>
        Category
        <select
          key={type}
          required
          name="categoryId"
          defaultValue={type === entry?.type ? entry.categoryId : ""}
        >
          <option value="">Select a category</option>
          {choices.map((c) => (
            <option key={c.id} value={c.id}>
              {c.name}
            </option>
          ))}
        </select>
      </label>
      {!choices.length && <Link to="/categories">Create a category first</Link>}
      <label>
        Description (optional)
        <input
          name="description"
          maxLength={255}
          defaultValue={entry?.description}
          placeholder="What was this for?"
        />
      </label>
      {error && <p role="alert">{error}</p>}
      <div className="actions">
        <button className="primary" disabled={busy}>
          Save transaction
        </button>
        <Link to="/transactions">Cancel</Link>
      </div>
    </form>
  );
}
export function Categories() {
  const [cats, reload, status] = useLoad("/categories"),
    [selected, set] = useState(null),
    [error, fail] = useState(""),
    [busy, wait] = useState(false);
  const input = useRef();
  async function save(e) {
    e.preventDefault();
    const form = e.currentTarget;
    const data = Object.fromEntries(new FormData(form));
    wait(true);
    try {
      if (selected) await api.put("/categories/" + selected.id, data);
      else await api.post("/categories", data);
      set(null);
      form.reset();
      fail("");
      reload();
    } catch (e) {
      fail(message(e));
    } finally {
      wait(false);
    }
  }
  async function remove(c) {
    if (!confirm("Delete " + c.name + "?")) return;
    try {
      await api.delete("/categories/" + c.id);
      fail("");
      set(null);
      reload();
    } catch (e) {
      fail(message(e));
    }
  }
  return (
    <>
      <Header title="Categories" />
      <form className="panel filters" key={selected?.id || 0} onSubmit={save}>
        <label>
          Category name
          <input
            ref={input}
            name="name"
            defaultValue={selected?.name}
            required
            maxLength={60}
            placeholder="e.g. Travel"
          />
        </label>
        <label>
          Type
          <select name="type" defaultValue={selected?.type}>
            <Types />
          </select>
        </label>
        <button className="primary" disabled={busy}>
          {selected ? "Save changes" : "Add category"}
        </button>
        {selected && (
          <button type="button" onClick={() => set(null)}>
            Cancel
          </button>
        )}
      </form>
      {error && <p role="alert">{error}</p>}
      {status}
      {cats && (
        <div className="split">
          {["EXPENSE", "INCOME"].map((t) => (
            <div className="panel" key={t}>
              <h2>{t === "EXPENSE" ? "Expenses" : "Income"}</h2>
              {cats
                .filter((c) => c.type === t)
                .map((c) => (
                  <div key={c.id} className="between category">
                    {c.name}
                    <div className="actions">
                      <button
                        className="icon"
                        aria-label={"Rename " + c.name}
                        onClick={() => {
                          set(c);
                          fail("");
                          requestAnimationFrame(() => input.current?.focus());
                        }}
                      >
                        <Pencil />
                      </button>
                      <button
                        className="icon"
                        aria-label={"Delete " + c.name}
                        onClick={() => remove(c)}
                      >
                        <Trash2 />
                      </button>
                    </div>
                  </div>
                ))}
            </div>
          ))}
        </div>
      )}
    </>
  );
}
export function Budgets() {
  const { month } = useOutletContext(),
    [s, reload, status] = useSummary(),
    [error, fail] = useState(""),
    [busy, wait] = useState(false);
  const url = "/budgets/" + month.replace("-", "/");
  async function update(e) {
    if (e) e.preventDefault();
    else if (!confirm("Remove the spending limit for this month?")) return;
    wait(true);
    try {
      if (e)
        await api.put(url, {
          amountLimit: new FormData(e.currentTarget).get("amount"),
        });
      else await api.delete(url);
      fail("");
      reload();
    } catch (err) {
      fail(message(err));
    } finally {
      wait(false);
    }
  }
  return (
    <>
      <Header title="Budget">
        <Month />
      </Header>
      {status}
      {s && (
        <div className="split">
          <form
            className="panel editor"
            key={month + s.limit}
            onSubmit={update}
          >
            <h2>Spending limit</h2>
            <Amount label="Monthly limit (₹)" value={s.limit || ""} />
            {error && <p role="alert">{error}</p>}
            <div className="actions">
              <button className="primary" disabled={busy}>
                Save limit
              </button>
              {s.limit && (
                <button type="button" disabled={busy} onClick={() => update()}>
                  Remove limit
                </button>
              )}
            </div>
          </form>
          <Progress s={s} edit={false} />
        </div>
      )}
    </>
  );
}
