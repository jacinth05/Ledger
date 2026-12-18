export const money = (n) =>
  new Intl.NumberFormat("en-IN", {
    style: "currency",
    currency: "INR",
    maximumFractionDigits: 2,
    minimumFractionDigits: 0,
  }).format(Number(n));
export const day = (d) =>
  new Date(d + "T12:00:00").toLocaleDateString("en-IN", {
    month: "short",
    day: "numeric",
    year: "numeric",
  });
export function today() {
  const now = new Date();
  return new Date(now - now.getTimezoneOffset() * 60000)
    .toISOString()
    .slice(0, 10);
}
export function range(month) {
  const [y, m] = month.split("-").map(Number);
  return { from: month + "-01", to: month + "-" + new Date(y, m, 0).getDate() };
}
export function shift(month, change) {
  const d = new Date(month + "-01T12:00:00");
  d.setMonth(d.getMonth() + change);
  return d.getFullYear() + "-" + String(d.getMonth() + 1).padStart(2, "0");
}
