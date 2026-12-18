import React, { createContext, useContext, useEffect, useState } from "react";
import { createRoot } from "react-dom/client";
import {
  BrowserRouter,
  Routes,
  Route,
  NavLink,
  Link,
  Navigate,
  Outlet,
  useNavigate,
  useLocation,
} from "react-router-dom";
import {
  Layers,
  LayoutDashboard,
  ArrowRightLeft,
  Tags,
  ChartPie,
  ArrowRight,
  LogOut,
  Eye,
  EyeOff,
} from "lucide-react";
import "@fontsource-variable/manrope";
import "./style.css";
import { authenticate, renew, message } from "./api";
import { Dashboard, Transactions, Edit, Categories, Budgets } from "./pages";
import { today } from "./format";
const Session = createContext();
function Brand() {
  return (
    <div className="brand">
      <Layers size={30} strokeWidth={2.6} />
      Ledger
    </div>
  );
}
function SignIn({ register = false }) {
  const { user, setUser } = useContext(Session);
  const [error, fail] = useState(""),
    [busy, wait] = useState(false),
    [visible, show] = useState(false);
  const navigate = useNavigate();
  if (user) return <Navigate to="/" replace />;
  async function submit(e) {
    e.preventDefault();
    wait(true);
    fail("");
    const { name, email, password } = Object.fromEntries(
      new FormData(e.currentTarget),
    );
    try {
      if (register)
        await authenticate("register", { name, email: email.trim(), password });
      setUser(
        (await authenticate("login", { email: email.trim(), password })).user,
      );
      navigate("/", { replace: true });
    } catch (err) {
      fail(message(err));
    } finally {
      wait(false);
    }
  }
  return (
    <div className="auth">
      <section className="poster">
        <Brand />
        <div className="slogan">
          <div className="eyebrow">Personal finance</div>
          <h1>
            Every rupee,
            <br />
            <em>accounted for.</em>
          </h1>
          <p>
            See what came in, where it went and how much you have left this
            month.
          </p>
        </div>
        <div className="art" aria-hidden="true">
          {Array.from({ length: 18 }, (_, i) => (
            <i key={i} style={{ transform: "rotate(" + i * 5 + "deg)" }} />
          ))}
        </div>
      </section>
      <main>
        <form onSubmit={submit}>
          <Brand />
          <h2>{register ? "Create your account" : "Welcome back"}</h2>
          <p>
            {register
              ? "Start tracking your income and expenses."
              : "Sign in to your Ledger account."}
          </p>
          {register && (
            <label>
              Full name
              <input
                name="name"
                required
                maxLength="100"
                autoComplete="name"
                placeholder="Your name"
              />
            </label>
          )}
          <label>
            Email address
            <input
              name="email"
              type="email"
              autoComplete="email"
              placeholder="you@example.com"
              required
              maxLength="254"
            />
          </label>
          <label>
            Password
            <span className="password">
              <input
                name="password"
                type={visible ? "text" : "password"}
                required
                minLength={8}
                maxLength={72}
                placeholder={
                  register ? "At least 8 characters" : "Enter your password"
                }
                autoComplete={register ? "new-password" : "current-password"}
              />
              <button
                type="button"
                className="icon"
                aria-label={visible ? "Hide password" : "Show password"}
                onClick={() => show(!visible)}
              >
                {visible ? <EyeOff /> : <Eye />}
              </button>
            </span>
          </label>
          {error && <p role="alert">{error}</p>}
          <button className="primary" disabled={busy}>
            {busy ? "Please wait…" : register ? "Create account" : "Sign in"}
            <ArrowRight />
          </button>
          <p className="foot">
            {register ? "Already registered?" : "New to Ledger?"}{" "}
            <Link to={register ? "/login" : "/register"}>
              {register ? "Sign in" : "Create account"}
            </Link>
          </p>
        </form>
      </main>
    </div>
  );
}
function Shell() {
  const { user, setUser } = useContext(Session),
    [month, setMonth] = useState(today().slice(0, 7));
  const loc = useLocation();
  if (!user) return <Navigate to="/login" replace />;
  async function logout() {
    try {
      await authenticate("logout");
      setUser(null);
    } catch (e) {
      alert(message(e));
    }
  }
  return (
    <div className="layout">
      <aside>
        <Brand />
        <nav>
          {[
            ["/", LayoutDashboard, "Overview"],
            ["/transactions", ArrowRightLeft, "Transactions"],
            ["/categories", Tags, "Categories"],
            ["/budgets", ChartPie, "Budget"],
          ].map(([url, Icon, name]) => (
            <NavLink key={url} to={url}>
              <Icon />
              {name}
            </NavLink>
          ))}
        </nav>
        <div className="profile">
          <strong>{user.name[0].toUpperCase()}</strong>
          <div>
            {user.name}
            <small>{user.email}</small>
          </div>
          <button
            className="icon"
            title="Sign out"
            aria-label="Sign out"
            onClick={logout}
          >
            <LogOut />
          </button>
        </div>
      </aside>
      <main key={loc.pathname}>
        <Outlet context={{ month, setMonth, user }} />
      </main>
    </div>
  );
}
function App() {
  const [user, setUser] = useState(),
    [error, setError] = useState("");
  useEffect(() => {
    const clear = () => setUser(null);
    window.addEventListener("signedout", clear);
    renew()
      .then((r) => setUser(r.user))
      .catch((e) => {
        if (e.response?.status === 401) clear();
        else setError(message(e));
      });
    return () => window.removeEventListener("signedout", clear);
  }, []);
  if (user === undefined)
    return (
      <div className="center">
        {error ? (
          <>
            <p>{error}</p>
            <button onClick={() => location.reload()}>Retry</button>
          </>
        ) : (
          "Opening Ledger…"
        )}
      </div>
    );
  return (
    <Session.Provider value={{ user, setUser }}>
      <Routes>
        <Route path="/login" element={<SignIn key="login" />} />
        <Route path="/register" element={<SignIn register key="register" />} />
        <Route element={<Shell />}>
          <Route index element={<Dashboard />} />
          <Route path="/transactions" element={<Transactions />} />
          <Route path="/transactions/new" element={<Edit />} />
          <Route path="/transactions/:id/edit" element={<Edit />} />
          <Route path="/categories" element={<Categories />} />
          <Route path="/budgets" element={<Budgets />} />
        </Route>
        <Route path="*" element={<Navigate to="/" replace />} />
      </Routes>
    </Session.Provider>
  );
}
createRoot(document.getElementById("root")).render(
  <BrowserRouter>
    <App />
  </BrowserRouter>,
);
