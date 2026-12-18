import axios from "axios";
const options = {
  baseURL: import.meta.env.VITE_API_BASE_URL || "/api",
  withCredentials: true,
  timeout: 15000,
};
export const api = axios.create(options);
const auth = axios.create(options);
let access, refreshing;
export function message(e) {
  const data = e.response?.data;
  if (data?.fieldErrors)
    return Object.entries(data.fieldErrors)
      .map(([k, v]) => k + " " + v)
      .join(". ");
  return (
    data?.message ||
    (e.response
      ? "Request failed. Please try again."
      : "Cannot reach the server. Check your connection.")
  );
}
export async function authenticate(path, body) {
  const { data: csrf } = await auth.get("/auth/csrf");
  const { data } = await auth.post("/auth/" + path, body || {}, {
    headers: { [csrf.headerName]: csrf.token },
  });
  if (path === "logout") access = null;
  if (data?.accessToken) access = data.accessToken;
  return data;
}
export function renew() {
  if (!refreshing)
    refreshing = authenticate("refresh").finally(() => {
      refreshing = null;
    });
  return refreshing;
}
api.interceptors.request.use((config) => {
  if (access) config.headers.Authorization = "Bearer " + access;
  return config;
});
api.interceptors.response.use(
  (r) => r,
  async (error) => {
    const config = error.config;
    if (error.response?.status !== 401 || config.retried) throw error;
    config.retried = true;
    try {
      if (config.headers.Authorization === "Bearer " + access) await renew();
    } catch (e) {
      if (e.response?.status === 401) {
        access = null;
        window.dispatchEvent(new Event("signedout"));
      }
      throw e;
    }
    return api(config);
  },
);
