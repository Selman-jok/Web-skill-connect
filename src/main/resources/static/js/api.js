import { t } from "./i18n.js";

const TOKEN_KEY = "skillconnect_token";
const USER_KEY = "skillconnect_user";

export function getToken() {
  return localStorage.getItem(TOKEN_KEY) || "";
}

export function getStoredUser() {
  try {
    const raw = localStorage.getItem(USER_KEY);
    return raw ? JSON.parse(raw) : null;
  } catch {
    return null;
  }
}

export function setSession(user, token) {
  if (token) localStorage.setItem(TOKEN_KEY, token);
  if (user) localStorage.setItem(USER_KEY, JSON.stringify(user));
}

export function clearSession() {
  localStorage.removeItem(TOKEN_KEY);
  localStorage.removeItem(USER_KEY);
}

export function esc(value) {
  if (value === null || value === undefined) return "";
  return String(value)
    .replace(/&/g, "&amp;")
    .replace(/</g, "&lt;")
    .replace(/>/g, "&gt;")
    .replace(/"/g, "&quot;")
    .replace(/'/g, "&#39;");
}

export function toast(message, isError = false) {
  const root = document.getElementById("toast-root");
  if (!root) return;
  const el = document.createElement("div");
  el.className = "toast" + (isError ? " error" : "");
  el.textContent = message;
  root.appendChild(el);
  setTimeout(() => el.remove(), 4200);
}

export async function api(path, { method = "GET", body, raw = false } = {}) {
  const headers = {};
  const token = getToken();
  if (token) headers["Authorization"] = `Bearer ${token}`;
  if (body !== undefined) headers["Content-Type"] = "application/json";

  const res = await fetch(`/api/v1${path}`, {
    method,
    headers,
    body: body !== undefined ? JSON.stringify(body) : undefined,
  });

  if (raw) return res;
  if (res.status === 204) return null;

  const text = await res.text();
  let payload = {};
  try {
    payload = text ? JSON.parse(text) : {};
  } catch {
    payload = { error: { code: "INVALID_RESPONSE", message: text } };
  }

  if (!res.ok) {
    const err = payload.error || {};
    const error = new Error(err.message || `Request failed (${res.status})`);
    error.status = res.status;
    error.code = err.code;
    error.fields = err.fields;
    throw error;
  }
  return payload.data;
}

export async function fetchProtectedMediaUrl(mediaId) {
  const token = getToken();
  const res = await fetch(`/api/v1/media/${mediaId}`, {
    headers: token ? { Authorization: `Bearer ${token}` } : {},
  });
  if (!res.ok) throw new Error("Unable to load file");
  const blob = await res.blob();
  return URL.createObjectURL(blob);
}

export function fileToUploadPayload(file, title = "") {
  return new Promise((resolve, reject) => {
    const reader = new FileReader();
    reader.onload = () => {
      const result = String(reader.result || "");
      const idx = result.indexOf(",");
      const base64 = idx >= 0 ? result.slice(idx + 1) : result;
      resolve({
        mime: file.type || "application/octet-stream",
        content: base64,
        title: title || file.name,
      });
    };
    reader.onerror = () => reject(new Error("Failed to read file"));
    reader.readAsDataURL(file);
  });
}

export function statusBadge(status) {
  const label = t(status).replace(/_/g, " ");
  let cls = "badge";
  if (["approved", "confirmed", "completed", "available", "paid"].includes(status)) cls += " badge-success";
  else if (["pending", "in_review", "accepted", "in_progress", "busy"].includes(status)) cls += " badge-warning";
  else if (["rejected", "cancelled", "failed"].includes(status)) cls += " badge-danger";
  return `<span class="${cls}">${esc(label)}</span>`;
}

export function fmtDate(iso) {
  if (!iso) return "—";
  try {
    return new Date(iso).toLocaleString();
  } catch {
    return iso;
  }
}

export function fmtMoney(val) {
  if (val === null || val === undefined || val === "") return "—";
  return `${Number(val).toLocaleString()} ETB`;
}
