import { api, clearSession, esc, fmtDate, getToken, setSession, toast } from "./api.js?v=5";
import { getLang, setLang, t } from "./i18n.js?v=5";
import {
  renderDirectory, renderForgotPassword, renderHome, renderLogin,
  renderRegisterChoice, renderRegisterForm, renderResetPassword, renderWorkerProfile
} from "./pages-public.js?v=5";
import { renderApiTester } from "./pages-tester.js?v=5";
import {
  renderAdminAccounts, renderAdminVerifications, renderAnalytics, renderBookingDetail,
  renderBookingForm, renderDashboard, renderFavorites, renderMessages, renderPortfolio,
  renderProfile, renderRequestsList, renderWorkerVerification
} from "./pages-workspace.js?v=5";

const NAV_BY_ROLE = {
  customer: [
    ["Dashboard", "/customer/dashboard"],
    ["Find professionals", "/customer/workers"],
    ["My requests", "/customer/requests"],
    ["Favorites", "/customer/favorites"],
    ["Messages", "/customer/messages"],
    ["Profile", "/customer/profile"],
    ["API Tester", "/api-tester"],
  ],
  worker: [
    ["Dashboard", "/worker/dashboard"],
    ["Requests", "/worker/requests"],
    ["Portfolio", "/worker/portfolio"],
    ["Analytics", "/worker/analytics"],
    ["Verification", "/worker/verification"],
    ["Messages", "/worker/messages"],
    ["Profile", "/worker/profile"],
    ["API Tester", "/api-tester"],
  ],
  admin: [
    ["Dashboard", "/admin/dashboard"],
    ["Workers", "/admin/workers"],
    ["Customers", "/admin/customers"],
    ["Jobs", "/admin/jobs"],
    ["Verification requests", "/admin/verification-requests"],
    ["Settings", "/admin/settings"],
    ["API Tester", "/api-tester"],
  ],
};

const state = { user: null };
const navStack = [window.location.pathname + window.location.search];
let navIndex = 0;
window.history.replaceState({ navIdx: 0 }, "", navStack[0]);

function applyStoredTheme() {
  if (localStorage.getItem("skillconnect_theme") === "dark") {
    document.documentElement.classList.add("dark");
  }
  setLang(getLang());
}

function toggleTheme() {
  const isDark = document.documentElement.classList.toggle("dark");
  localStorage.setItem("skillconnect_theme", isDark ? "dark" : "light");
}

function toggleLanguage() {
  setLang(getLang() === "en" ? "am" : "en");
  route();
}

export function navigate(path) {
  const current = window.location.pathname + window.location.search;
  if (current !== path) {
    navStack.splice(navIndex + 1);
    navStack.push(path);
    navIndex = navStack.length - 1;
    window.history.pushState({ navIdx: navIndex }, "", path);
  }
  route();
}

export function goBack(fallback = "/") {
  if (navIndex > 0) {
    window.history.back();
  } else if (window.location.pathname + window.location.search !== fallback) {
    navigate(fallback);
  }
}

export function goForward() {
  if (navIndex < navStack.length - 1) {
    window.history.forward();
  }
}

document.addEventListener("click", (e) => {
  const backBtn = e.target.closest("[data-back]");
  if (backBtn) {
    e.preventDefault();
    goBack(backBtn.getAttribute("data-back") || "/");
    return;
  }
  const fwdBtn = e.target.closest("[data-forward]");
  if (fwdBtn) {
    e.preventDefault();
    goForward();
    return;
  }
  const link = e.target.closest("a[data-link]");
  if (link) {
    e.preventDefault();
    navigate(link.getAttribute("data-link"));
  }
});
window.addEventListener("popstate", (e) => {
  if (e.state && typeof e.state.navIdx === "number") {
    navIndex = e.state.navIdx;
  } else {
    const current = window.location.pathname + window.location.search;
    const found = navStack.indexOf(current);
    if (found >= 0) navIndex = found;
  }
  route();
});

async function syncSession() {
  if (!getToken()) {
    state.user = null;
    return;
  }
  try {
    state.user = await api("/auth/me");
    setSession(state.user);
  } catch {
    clearSession();
    state.user = null;
  }
}

async function openNotificationsModal() {
  const data = await api("/workspace/notifications?limit=25");
  const modal = document.createElement("div");
  modal.className = "modal-backdrop";
  modal.innerHTML = `
    <div class="modal-card stack">
      <div class="row-between">
        <h2 style="margin:0;font-size:18px;">${esc(t("Notifications"))} (${data.unread || 0} unread)</h2>
        <div class="row">
          <button id="notif-read-all" class="btn btn-outline btn-sm">Mark all read</button>
          <button id="notif-close" class="btn btn-sm">Close</button>
        </div>
      </div>
      <div class="stack" style="gap:8px;">
        ${(data.items || []).length === 0 ? `<p class="muted">No notifications.</p>` : data.items.map(n => `
          <div class="row-between" style="padding:8px 10px;border:1px solid var(--border);border-radius:8px;background:${n.readAt ? "transparent" : "var(--accent)"};">
            <span><strong>${esc(n.kind.replace(/_/g, " "))}</strong></span>
            <span class="muted" style="font-size:12px;">${fmtDate(n.createdAt)}</span>
          </div>
        `).join("")}
      </div>
    </div>
  `;
  document.body.appendChild(modal);
  modal.querySelector("#notif-close").addEventListener("click", () => modal.remove());
  modal.querySelector("#notif-read-all").addEventListener("click", async () => {
    await api("/workspace/notifications/read", { method: "PATCH" });
    toast("Notifications marked as read.");
    modal.remove();
    route();
  });
}

function isSubPage(path) {
  return /^\/(workers\/[0-9a-f-]+|register-customer|register-worker|forgot-password|reset-password|customer\/requests\/new\/[0-9a-f-]+|customer\/requests\/[0-9a-f-]+|worker\/requests\/[0-9a-f-]+|admin\/jobs\/[0-9a-f-]+|admin\/verification-requests\/[0-9a-f-]+)$/i.test(path);
}

function fallbackForPath(path) {
  if (/^\/workers\/[0-9a-f-]+$/i.test(path)) return "/workers";
  if (/^\/(register-customer|register-worker)$/i.test(path)) return "/register";
  if (/^\/(forgot-password|reset-password)$/i.test(path)) return "/login";
  if (/^\/customer\/requests\/new\/[0-9a-f-]+$/i.test(path)) return "/customer/workers";
  if (/^\/customer\/requests\/[0-9a-f-]+$/i.test(path)) return "/customer/requests";
  if (/^\/worker\/requests\/[0-9a-f-]+$/i.test(path)) return "/worker/requests";
  if (/^\/admin\/jobs\/[0-9a-f-]+$/i.test(path)) return "/admin/jobs";
  if (/^\/admin\/verification-requests\/[0-9a-f-]+$/i.test(path)) return "/admin/verification-requests";
  return "/";
}

async function mountWithOptionalBack(slot, mainCb) {
  await mainCb(slot);
  const path = window.location.pathname;
  if (navIndex > 0 || isSubPage(path)) {
    const bar = document.createElement("div");
    bar.style.marginBottom = "14px";
    bar.innerHTML = `<button type="button" data-back="${esc(fallbackForPath(path))}" class="btn btn-outline btn-sm">← Back</button>`;
    slot.prepend(bar);
  }
}

function renderPublicShell(mainCb) {
  const app = document.getElementById("app");
  app.innerHTML = `
    <header class="public-header">
      <div class="public-header-inner">
        <a href="/" data-link="/" class="brand-link">
          <span class="brand-badge">SC</span>
          <span>${esc(t("Skill Connect"))}</span>
        </a>
        <nav class="nav-links">
          <a href="/workers" data-link="/workers" class="btn btn-outline btn-sm">${esc(t("Find professionals"))}</a>
          <a href="/api-tester" data-link="/api-tester" class="btn btn-outline btn-sm">${esc(t("API Tester"))}</a>
          <button id="lang-btn" class="btn btn-outline btn-sm">${getLang() === "en" ? "አማርኛ" : "EN"}</button>
          <button id="theme-btn" class="btn btn-outline btn-sm" title="Toggle theme">◐</button>
          ${state.user
            ? `<a href="/${state.user.role}/dashboard" data-link="/${state.user.role}/dashboard" class="btn btn-sm">${esc(t("Dashboard"))}</a>`
            : `<a href="/login" data-link="/login" class="btn btn-outline btn-sm">${esc(t("Sign in"))}</a>
               <a href="/register" data-link="/register" class="btn btn-sm">${esc(t("Join"))}</a>`
          }
        </nav>
      </div>
    </header>
    <main id="page-slot" class="main-container"></main>
  `;
  app.querySelector("#theme-btn")?.addEventListener("click", toggleTheme);
  app.querySelector("#lang-btn")?.addEventListener("click", toggleLanguage);
  return mountWithOptionalBack(app.querySelector("#page-slot"), mainCb);
}

async function renderAppShell(mainCb) {
  const app = document.getElementById("app");
  const u = state.user;
  const pathname = window.location.pathname;
  const links = NAV_BY_ROLE[u.role] || [];
  let unreadCount = 0;
  try {
    const n = await api("/workspace/notifications?limit=1");
    unreadCount = n.unread || 0;
  } catch {}

  app.innerHTML = `
    <div class="app-layout">
      <aside id="app-sidebar" class="app-sidebar">
        <a href="/${u.role}/dashboard" data-link="/${u.role}/dashboard" class="app-sidebar-brand">
          <span class="brand-badge">SC</span>
          <div>
            <div style="font-weight:700;">${esc(t("Skill Connect"))}</div>
            <div class="muted" style="font-size:11px;text-transform:capitalize;">${esc(u.role)} workspace</div>
          </div>
        </a>
        <nav class="app-sidebar-nav">
          ${links.map(([label, href]) => {
            const active = pathname === href || pathname.startsWith(href + "/");
            return `<a href="${href}" data-link="${href}" class="side-link ${active ? "active" : ""}">${esc(t(label))}</a>`;
          }).join("")}
        </nav>
        <div class="app-sidebar-footer">
          <div style="font-weight:600;overflow:hidden;text-overflow:ellipsis;white-space:nowrap;">${esc(u.fullName)}</div>
          <div class="muted" style="overflow:hidden;text-overflow:ellipsis;white-space:nowrap;">${esc(u.email)}</div>
        </div>
      </aside>
      <div class="app-main">
        <header class="app-topbar">
          <div class="row">
            <button id="drawer-btn" class="btn btn-outline btn-sm mobile-menu-btn">☰</button>
            <a href="/" data-link="/" class="btn btn-outline btn-sm">Public Marketplace</a>
          </div>
          <div class="row">
            <button id="notif-btn" class="btn btn-outline btn-sm">🔔 ${unreadCount > 0 ? `<span class="badge">${unreadCount}</span>` : ""}</button>
            <button id="lang-btn" class="btn btn-outline btn-sm">${getLang() === "en" ? "አማርኛ" : "EN"}</button>
            <button id="theme-btn" class="btn btn-outline btn-sm">◐</button>
            <button id="logout-btn" class="btn btn-outline btn-sm">${esc(t("Sign out"))}</button>
          </div>
        </header>
        <main id="page-slot" class="app-content"></main>
      </div>
    </div>
  `;

  app.querySelector("#drawer-btn")?.addEventListener("click", () => app.querySelector("#app-sidebar").classList.toggle("open"));
  app.querySelector("#theme-btn")?.addEventListener("click", toggleTheme);
  app.querySelector("#lang-btn")?.addEventListener("click", toggleLanguage);
  app.querySelector("#notif-btn")?.addEventListener("click", openNotificationsModal);
  app.querySelector("#logout-btn")?.addEventListener("click", async () => {
    try { await api("/auth/logout", { method: "POST" }); } catch {}
    clearSession();
    state.user = null;
    navigate("/login");
  });

  return mountWithOptionalBack(app.querySelector("#page-slot"), mainCb);
}

async function route() {
  const path = window.location.pathname;
  const qp = new URLSearchParams(window.location.search);

  try {
    if (path === "/" || path === "/index.html") {
      await renderPublicShell(c => renderHome(c, state, navigate));
    } else if (path === "/workers") {
      await renderPublicShell(c => renderDirectory(c, state, navigate, qp));
    } else if (/^\/workers\/[0-9a-f-]+$/i.test(path)) {
      const id = path.split("/")[2];
      await renderPublicShell(c => renderWorkerProfile(c, state, navigate, id));
    } else if (path === "/login") {
      await renderPublicShell(c => renderLogin(c, state, navigate));
    } else if (path === "/register") {
      await renderPublicShell(c => renderRegisterChoice(c));
    } else if (path === "/register-customer") {
      await renderPublicShell(c => renderRegisterForm(c, "customer", navigate));
    } else if (path === "/register-worker") {
      await renderPublicShell(c => renderRegisterForm(c, "worker", navigate));
    } else if (path === "/forgot-password") {
      await renderPublicShell(c => renderForgotPassword(c));
    } else if (path === "/reset-password") {
      await renderPublicShell(c => renderResetPassword(c, navigate, qp));
    } else if (path === "/api-tester") {
      if (state.user) {
        await renderAppShell(c => renderApiTester(c));
      } else {
        await renderPublicShell(c => renderApiTester(c));
      }
    } else if (/^\/(customer|worker|admin)(\/.*)?$/.test(path)) {
      if (!state.user) {
        navigate("/login");
        return;
      }
      const rolePrefix = path.split("/")[1];
      if (rolePrefix !== state.user.role) {
        navigate(`/${state.user.role}/dashboard`);
        return;
      }
      await renderAppShell(async (c) => {
        if (path === `/${rolePrefix}` || path === `/${rolePrefix}/dashboard`) {
          await renderDashboard(c, state, navigate);
        } else if (path === "/customer/workers") {
          await renderDirectory(c, state, navigate, qp);
        } else if (/^\/customer\/requests\/new\/[0-9a-f-]+$/i.test(path)) {
          await renderBookingForm(c, state, navigate, path.split("/")[4]);
        } else if (path === `/${rolePrefix}/requests` || path === "/admin/jobs") {
          await renderRequestsList(c, state);
        } else if (/^\/(customer\/requests|worker\/requests|admin\/jobs)\/[0-9a-f-]+$/i.test(path)) {
          await renderBookingDetail(c, state, navigate, path.split("/")[3]);
        } else if (path === "/customer/favorites") {
          await renderFavorites(c);
        } else if (path === "/worker/portfolio") {
          await renderPortfolio(c);
        } else if (path === "/worker/analytics") {
          await renderAnalytics(c);
        } else if (path === "/worker/verification") {
          await renderWorkerVerification(c);
        } else if (path === `/${rolePrefix}/messages`) {
          await renderMessages(c, state, qp);
        } else if (path === `/${rolePrefix}/profile` || path === "/admin/settings") {
          await renderProfile(c, state, navigate);
        } else if (path === "/admin/workers") {
          await renderAdminAccounts(c, "worker");
        } else if (path === "/admin/customers") {
          await renderAdminAccounts(c, "customer");
        } else if (path === "/admin/verification-requests") {
          await renderAdminVerifications(c, navigate, null);
        } else if (/^\/admin\/verification-requests\/[0-9a-f-]+$/i.test(path)) {
          await renderAdminVerifications(c, navigate, path.split("/")[3]);
        } else {
          c.innerHTML = `<div class="panel"><h1>Page not found</h1><a href="/${rolePrefix}/dashboard" data-link="/${rolePrefix}/dashboard" class="btn">Back to Dashboard</a></div>`;
        }
      });
    } else {
      await renderPublicShell((c) => {
        c.innerHTML = `<div class="panel stack"><h1>Page not found</h1><a href="/" data-link="/" class="btn">Return to Skill Connect</a></div>`;
      });
    }
  } catch (err) {
    console.error(err);
    const slot = document.getElementById("page-slot") || document.getElementById("app");
    slot.innerHTML = `<div class="panel stack"><h2>Unable to load view</h2><p class="muted">${esc(err.message)}</p><button onclick="location.reload()" class="btn btn-sm">Retry</button></div>`;
  }
}

(async function init() {
  applyStoredTheme();
  await syncSession();
  await route();
})();
