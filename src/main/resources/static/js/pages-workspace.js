import {
  api, clearSession, esc, fetchProtectedMediaUrl, fileToUploadPayload,
  fmtDate, fmtMoney, setSession, statusBadge, toast
} from "./api.js?v=5";
import { t } from "./i18n.js?v=5";
import { workerCardHtml } from "./pages-public.js?v=5";

export async function renderDashboard(container, state, navigate) {
  const user = state.user;
  const data = await api("/workspace/dashboard");

  if (user.role === "admin") {
    const statuses = data.statuses || {};
    const months = data.months || [];
    const maxReq = Math.max(1, ...months.map(m => m.requests || 0));

    container.innerHTML = `
      <div class="stack">
        <div>
          <h1 class="page-title">Admin Overview</h1>
          <p class="muted" style="margin:4px 0 0;">Platform accounts, booking activity, and verification queue.</p>
        </div>
        <div class="stat-grid">
          <div class="stat-card"><div class="stat-label">Active Users</div><div class="stat-value">${data.users}</div></div>
          <div class="stat-card"><div class="stat-label">Workers</div><div class="stat-value">${data.workers}</div></div>
          <div class="stat-card"><div class="stat-label">Customers</div><div class="stat-value">${data.customers}</div></div>
          <div class="stat-card"><div class="stat-label">Pending Verifications</div><div class="stat-value">${data.pendingVerifications}</div></div>
          <div class="stat-card"><div class="stat-label">Total Bookings</div><div class="stat-value">${data.total}</div></div>
          <div class="stat-card"><div class="stat-label">Active Bookings</div><div class="stat-value">${data.active}</div></div>
        </div>

        <div class="grid-2">
          <div class="panel stack">
            <h2 style="margin:0;font-size:17px;">6-Month Service Volume</h2>
            <div style="display:flex;align-items:flex-end;gap:12px;height:180px;padding-top:16px;border-bottom:1px solid var(--border);">
              ${months.map(m => {
                const reqH = Math.round(((m.requests || 0) / maxReq) * 140);
                const compH = Math.round(((m.completed || 0) / maxReq) * 140);
                return `
                  <div style="flex:1;display:flex;flex-direction:column;align-items:center;gap:4px;">
                    <div style="display:flex;align-items:flex-end;gap:3px;height:145px;">
                      <div title="Requests: ${m.requests}" style="width:14px;height:${Math.max(4, reqH)}px;background:var(--primary);border-radius:4px 4px 0 0;"></div>
                      <div title="Completed: ${m.completed}" style="width:14px;height:${Math.max(4, compH)}px;background:var(--secondary);border-radius:4px 4px 0 0;"></div>
                    </div>
                    <span class="muted" style="font-size:11px;">${esc(m.month)}</span>
                  </div>
                `;
              }).join("")}
            </div>
            <div class="row" style="font-size:12px;">
              <span><span style="display:inline-block;width:10px;height:10px;background:var(--primary);border-radius:2px;"></span> Requests</span>
              <span><span style="display:inline-block;width:10px;height:10px;background:var(--secondary);border-radius:2px;"></span> Completed</span>
            </div>
          </div>

          <div class="panel stack">
            <h2 style="margin:0;font-size:17px;">Bookings by Status</h2>
            <div class="grid-2" style="gap:8px;">
              ${Object.entries(statuses).map(([k, v]) => `
                <div class="row-between" style="padding:8px 10px;border:1px solid var(--border);border-radius:8px;">
                  <span>${statusBadge(k)}</span>
                  <strong>${v}</strong>
                </div>
              `).join("")}
            </div>
          </div>
        </div>
      </div>
    `;
    return;
  }

  const recent = await api("/requests?limit=5");
  const isWorker = user.role === "worker";

  container.innerHTML = `
    <div class="stack">
      <div class="row-between">
        <div>
          <h1 class="page-title">${esc(t("Dashboard"))}</h1>
          <p class="muted" style="margin:4px 0 0;">Welcome back, ${esc(user.fullName)}</p>
        </div>
        ${isWorker ? `
          <div class="row">
            ${statusBadge(data.verification || "not_submitted")}
            <button id="toggle-avail-btn" class="btn btn-outline btn-sm">
              Availability: <strong>${esc(data.availability || "available")}</strong>
            </button>
          </div>
        ` : `<a href="/customer/workers" data-link="/customer/workers" class="btn">Find professionals</a>`}
      </div>

      <div class="stat-grid">
        <div class="stat-card"><div class="stat-label">Total Requests</div><div class="stat-value">${data.total || 0}</div></div>
        <div class="stat-card"><div class="stat-label">Pending</div><div class="stat-value">${data.pending || 0}</div></div>
        <div class="stat-card"><div class="stat-label">Active</div><div class="stat-value">${data.active || 0}</div></div>
        <div class="stat-card"><div class="stat-label">Completed</div><div class="stat-value">${data.completed || 0}</div></div>
        ${isWorker
          ? `<div class="stat-card"><div class="stat-label">Rating</div><div class="stat-value">★ ${Number(data.rating || 0).toFixed(1)} (${data.reviewCount || 0})</div></div>
             <div class="stat-card"><div class="stat-label">Est. Earnings</div><div class="stat-value">${fmtMoney(data.estimatedEarnings)}</div></div>`
          : `<div class="stat-card"><div class="stat-label">Saved Favorites</div><div class="stat-value">${data.favorites || 0}</div></div>`
        }
      </div>

      <div class="panel stack">
        <div class="row-between">
          <h2 style="margin:0;font-size:17px;">Recent Service Requests</h2>
          <a href="/${user.role}/requests" data-link="/${user.role}/requests" class="btn btn-outline btn-sm">View all</a>
        </div>
        ${renderRequestsTable(recent.items || [], user.role)}
      </div>
    </div>
  `;

  container.querySelector("#toggle-avail-btn")?.addEventListener("click", async () => {
    const next = data.availability === "available" ? "busy" : "available";
    await api("/account/availability", { method: "PATCH", body: { availability: next } });
    toast(`Availability set to ${next}`);
    renderDashboard(container, state, navigate);
  });
}

function renderRequestsTable(items, role) {
  if (!items.length) return `<p class="muted">No requests found.</p>`;
  const base = role === "admin" ? "/admin/jobs" : `/${role}/requests`;
  return `
    <div class="table-wrap">
      <table class="data-table">
        <thead>
          <tr><th>Ref</th><th>Title</th><th>Customer</th><th>Professional</th><th>Budget</th><th>Status</th><th></th></tr>
        </thead>
        <tbody>
          ${items.map(b => `
            <tr>
              <td><code>${esc(b.reference)}</code></td>
              <td><strong>${esc(b.title)}</strong><div class="muted" style="font-size:11px;">${esc(b.category)}</div></td>
              <td>${esc(b.customerName)}</td>
              <td>${esc(b.workerName)}</td>
              <td>${fmtMoney(b.budget)}</td>
              <td>${statusBadge(b.status)}</td>
              <td><a href="${base}/${b.id}" data-link="${base}/${b.id}" class="btn btn-outline btn-sm">Open</a></td>
            </tr>
          `).join("")}
        </tbody>
      </table>
    </div>
  `;
}

export async function renderRequestsList(container, state) {
  let status = "";
  let q = "";
  let page = 1;

  const draw = async () => {
    const qs = new URLSearchParams({ page: String(page), limit: "15" });
    if (status) qs.set("status", status);
    if (q) qs.set("q", q);
    const data = await api(`/requests?${qs.toString()}`);

    container.innerHTML = `
      <div class="stack">
        <div class="row-between">
          <h1 class="page-title">${state.user.role === "admin" ? "All Platform Jobs" : "Service Requests"}</h1>
          <span class="muted">${data.total} total</span>
        </div>
        <form id="req-filter-form" class="panel row" style="gap:10px;">
          <input name="q" class="control" style="max-width:280px;" value="${esc(q)}" placeholder="Search title, reference, person..." />
          <select name="status" class="control" style="max-width:200px;">
            <option value="">All statuses</option>
            ${["pending", "accepted", "in_progress", "completed", "confirmed", "cancelled", "rejected"]
              .map(s => `<option value="${s}" ${status === s ? "selected" : ""}>${esc(t(s))}</option>`).join("")}
          </select>
          <button class="btn" type="submit">Filter</button>
        </form>
        ${renderRequestsTable(data.items || [], state.user.role)}
      </div>
    `;
    container.querySelector("#req-filter-form")?.addEventListener("submit", async (e) => {
      e.preventDefault();
      const fd = new FormData(e.target);
      q = String(fd.get("q") || "").trim();
      status = String(fd.get("status") || "");
      page = 1;
      await draw();
    });
  };
  await draw();
}

export async function renderBookingForm(container, state, navigate, workerId) {
  const detail = await api(`/workers/${workerId}`);
  const w = detail.worker;
  const minDate = new Date(Date.now() + 3600_000).toISOString().slice(0, 16);

  container.innerHTML = `
    <div style="max-width:680px;" class="stack">
      <div class="row-between">
        <div>
          <h1 class="page-title">New Service Request</h1>
          <p class="muted" style="margin:4px 0 0;">Send project details to <strong>${esc(w.fullName)}</strong> (${esc(w.category)})</p>
        </div>
        <a href="/workers/${w.id}" data-link="/workers/${w.id}" class="btn btn-outline btn-sm">Back to profile</a>
      </div>
      <form id="new-booking-form" class="panel stack">
        <label class="field">Request title (5-100 chars)
          <input name="title" required minlength="5" maxlength="100" class="control" placeholder="e.g. Repair living room ceiling light" />
        </label>
        <label class="field">Project description (20-1000 chars)
          <textarea name="description" required minlength="20" maxlength="1000" class="control" placeholder="Describe the issue, measurements, or materials..."></textarea>
        </label>
        <div class="grid-2">
          <label class="field">Project location
            <input name="location" required maxlength="200" class="control" value="${esc(state.user.city || "Addis Ababa")}" />
          </label>
          <label class="field">Preferred date &amp; time
            <input name="preferredAt" type="datetime-local" required min="${minDate}" class="control" value="${minDate}" />
          </label>
        </div>
        <div class="grid-2">
          <label class="field">Estimated budget in ETB (optional)
            <input name="budget" type="number" min="0" step="0.01" class="control" placeholder="${esc(w.rate)}" />
          </label>
          <label class="field">Project photos (up to 5)
            <input name="photos" type="file" accept="image/png,image/jpeg,image/webp" multiple class="control" style="height:auto;padding:6px;" />
          </label>
        </div>
        <div class="row-between">
          <span class="muted">You can message the professional once accepted.</span>
          <button type="submit" class="btn">Send request</button>
        </div>
      </form>
    </div>
  `;

  container.querySelector("#new-booking-form")?.addEventListener("submit", async (e) => {
    e.preventDefault();
    const form = e.target;
    const fd = new FormData(form);
    const files = Array.from(form.querySelector('input[name="photos"]').files || []).slice(0, 5);
    try {
      const photos = await Promise.all(files.map(f => fileToUploadPayload(f)));
      const isoPreferred = new Date(String(fd.get("preferredAt"))).toISOString();
      const budgetRaw = String(fd.get("budget") || "").trim();
      const created = await api("/requests", {
        method: "POST",
        body: {
          workerId,
          title: fd.get("title"),
          description: fd.get("description"),
          location: fd.get("location"),
          preferredAt: isoPreferred,
          budget: budgetRaw ? Number(budgetRaw) : null,
          photos,
        }
      });
      toast("Service request created!");
      navigate(`/customer/requests/${created.id}`);
    } catch (err) {
      toast(err.message, true);
    }
  });
}

export async function renderBookingDetail(container, state, navigate, bookingId) {
  const data = await api(`/requests/${bookingId}`);
  const b = data.booking;
  const events = data.events || [];
  const photos = data.photos || [];
  const review = data.review;
  const payment = data.payment;
  const role = state.user.role;

  const actions = [];
  if (role === "worker") {
    if (b.status === "pending") {
      actions.push({ action: "accept", label: "Accept request", cls: "btn" });
      actions.push({ action: "reject", label: "Decline request", cls: "btn btn-danger" });
    }
    if (b.status === "accepted") {
      actions.push({ action: "start", label: "Start work", cls: "btn" });
      actions.push({ action: "complete", label: "Mark complete", cls: "btn btn-gold" });
    }
    if (b.status === "in_progress") {
      actions.push({ action: "complete", label: "Mark complete", cls: "btn btn-gold" });
    }
  }
  if (role === "customer") {
    if (b.status === "completed") actions.push({ action: "confirm", label: "Confirm completion", cls: "btn" });
    if (["pending", "accepted"].includes(b.status)) actions.push({ action: "cancel", label: "Cancel request", cls: "btn btn-danger" });
  }

  const canMessage = ["accepted", "in_progress", "completed", "confirmed"].includes(b.status) && role !== "admin";
  const canReview = role === "customer" && ["completed", "confirmed"].includes(b.status) && !review;
  const canPay = role === "customer" && ["accepted", "in_progress", "completed", "confirmed"].includes(b.status)
    && b.budget && Number(b.budget) > 0 && !payment;

  container.innerHTML = `
    <div class="stack">
      <div class="row-between">
        <div>
          <div class="row"><code>${esc(b.reference)}</code> ${statusBadge(b.status)}</div>
          <h1 class="page-title" style="margin-top:4px;">${esc(b.title)}</h1>
        </div>
        <div class="row">
          ${canMessage ? `<a href="/${role}/messages?requestId=${b.id}" data-link="/${role}/messages?requestId=${b.id}" class="btn btn-outline">Open conversation</a>` : ""}
          ${actions.map(a => `<button class="${a.cls} booking-act-btn" data-action="${a.action}">${a.label}</button>`).join("")}
        </div>
      </div>

      <div class="grid-2">
        <div class="panel stack">
          <h2 style="margin:0;font-size:17px;">Project Details</h2>
          <p style="margin:0;">${esc(b.description)}</p>
          <div class="grid-2" style="font-size:13px;">
            <div><span class="muted">Category:</span> <strong>${esc(b.category)}</strong></div>
            <div><span class="muted">Budget:</span> <strong>${fmtMoney(b.budget)}</strong></div>
            <div><span class="muted">Location:</span> <strong>${esc(b.location)}</strong></div>
            <div><span class="muted">Preferred:</span> <strong>${fmtDate(b.preferredAt)}</strong></div>
            <div><span class="muted">Customer:</span> <strong>${esc(b.customerName)}</strong> ${b.customerPhone ? `(${esc(b.customerPhone)})` : ""}</div>
            <div><span class="muted">Professional:</span> <strong>${esc(b.workerName)}</strong> ${b.workerPhone ? `(${esc(b.workerPhone)})` : ""}</div>
          </div>
          ${photos.length ? `
            <div>
              <strong>Attachments (${photos.length})</strong>
              <div id="booking-photos" class="row" style="margin-top:8px;"></div>
            </div>
          ` : ""}
        </div>

        <div class="panel stack">
          <h2 style="margin:0;font-size:17px;">Timeline</h2>
          <div class="stack" style="gap:8px;">
            ${events.map(ev => `
              <div class="row-between" style="padding:8px 10px;border:1px solid var(--border);border-radius:8px;">
                ${statusBadge(ev.status)}
                <span class="muted" style="font-size:12px;">${fmtDate(ev.createdAt)}</span>
              </div>
            `).join("")}
          </div>

          ${payment ? `
            <div style="border-top:1px solid var(--border);padding-top:12px;">
              <strong>Payment Record</strong>
              <div class="row-between" style="margin-top:6px;">
                <span>${esc(payment.provider)} · <strong>${fmtMoney(payment.amount)}</strong></span>
                ${statusBadge(payment.status)}
              </div>
              <p class="muted" style="margin:4px 0 0;font-size:12px;">Pending obligation record (no live settlement configured).</p>
            </div>
          ` : canPay ? `
            <form id="payment-init-form" style="border-top:1px solid var(--border);padding-top:12px;" class="stack">
              <strong>Initiate Payment Record (${fmtMoney(b.budget)})</strong>
              <div class="row">
                <select name="provider" class="control" style="flex:1;">
                  <option value="Telebirr">Telebirr</option>
                  <option value="CBE Birr">CBE Birr</option>
                  <option value="Chapa">Chapa</option>
                </select>
                <button type="submit" class="btn btn-sm">Create record</button>
              </div>
            </form>
          ` : ""}
        </div>
      </div>

      ${review ? `
        <div class="panel">
          <strong>Customer Review</strong>
          <div class="row" style="margin-top:6px;">
            <span class="badge badge-gold">${"★".repeat(review.rating)}</span>
            <span>${esc(review.comment)}</span>
          </div>
        </div>
      ` : canReview ? `
        <form id="review-form" class="panel stack">
          <h2 style="margin:0;font-size:17px;">Leave a Review</h2>
          <div class="row">
            <label class="field" style="width:160px;">Rating
              <select name="rating" class="control">
                <option value="5">5 - Excellent</option>
                <option value="4">4 - Good</option>
                <option value="3">3 - Fair</option>
                <option value="2">2 - Poor</option>
                <option value="1">1 - Very poor</option>
              </select>
            </label>
            <label class="field" style="flex:1;">Comment
              <input name="comment" maxlength="500" class="control" placeholder="Share how the service went..." />
            </label>
            <button type="submit" class="btn" style="align-self:flex-end;">Submit review</button>
          </div>
        </form>
      ` : ""}
    </div>
  `;

  if (photos.length) {
    const holder = container.querySelector("#booking-photos");
    for (const p of photos) {
      try {
        const url = await fetchProtectedMediaUrl(p.id);
        const img = document.createElement("img");
        img.src = url;
        img.alt = p.title || "Photo";
        img.style.cssText = "width:100px;height:80px;object-fit:cover;border-radius:8px;border:1px solid var(--border);";
        holder.appendChild(img);
      } catch {}
    }
  }

  container.querySelectorAll(".booking-act-btn").forEach(btn => {
    btn.addEventListener("click", async () => {
      try {
        await api(`/requests/${bookingId}/status`, { method: "PATCH", body: { action: btn.dataset.action } });
        toast("Request status updated.");
        renderBookingDetail(container, state, navigate, bookingId);
      } catch (err) {
        toast(err.message, true);
      }
    });
  });

  container.querySelector("#payment-init-form")?.addEventListener("submit", async (e) => {
    e.preventDefault();
    try {
      await api(`/requests/${bookingId}/payments/initiate`, {
        method: "POST",
        body: { provider: new FormData(e.target).get("provider") }
      });
      toast("Pending payment record created.");
      renderBookingDetail(container, state, navigate, bookingId);
    } catch (err) {
      toast(err.message, true);
    }
  });

  container.querySelector("#review-form")?.addEventListener("submit", async (e) => {
    e.preventDefault();
    const fd = new FormData(e.target);
    try {
      await api(`/requests/${bookingId}/review`, {
        method: "POST",
        body: { rating: Number(fd.get("rating")), comment: fd.get("comment") }
      });
      toast("Review submitted!");
      renderBookingDetail(container, state, navigate, bookingId);
    } catch (err) {
      toast(err.message, true);
    }
  });
}

export async function renderFavorites(container) {
  const data = await api("/favorites");
  const items = data.items || [];
  container.innerHTML = `
    <div class="stack">
      <h1 class="page-title">Saved Professionals</h1>
      ${items.length === 0
        ? `<div class="panel">You haven't saved any professionals yet.</div>`
        : `<div class="cards-grid">${items.map(w => workerCardHtml(w, true, true)).join("")}</div>`
      }
    </div>
  `;
  container.querySelectorAll(".fav-toggle-btn").forEach(btn => {
    btn.addEventListener("click", async () => {
      await api(`/favorites/${btn.dataset.workerId}`, { method: "DELETE" });
      toast("Removed from favorites");
      renderFavorites(container);
    });
  });
}

export async function renderPortfolio(container) {
  const items = await api("/portfolio");
  container.innerHTML = `
    <div class="stack">
      <h1 class="page-title">Worker Portfolio</h1>
      <form id="portfolio-form" class="panel row" style="align-items:end;">
        <label class="field" style="flex:1;">Project title
          <input name="title" maxlength="120" class="control" placeholder="e.g. Custom hallway lighting" />
        </label>
        <label class="field" style="flex:1;">Project image (PNG, JPG, WebP up to 5 MB)
          <input name="file" type="file" accept="image/png,image/jpeg,image/webp" required class="control" style="height:auto;padding:6px;" />
        </label>
        <button type="submit" class="btn">Upload photo</button>
      </form>
      <div class="cards-grid">
        ${items.map(p => `
          <div class="service-card">
            <img class="worker-cover" src="/api/v1/media/${p.id}" alt="${esc(p.title)}" />
            <div class="row-between" style="padding:12px;">
              <strong>${esc(p.title || "Project")}</strong>
              <button class="btn btn-danger btn-sm del-port-btn" data-id="${p.id}">Delete</button>
            </div>
          </div>
        `).join("")}
      </div>
    </div>
  `;

  container.querySelector("#portfolio-form")?.addEventListener("submit", async (e) => {
    e.preventDefault();
    const form = e.target;
    const file = form.querySelector('input[name="file"]').files[0];
    if (!file) return;
    try {
      const payload = await fileToUploadPayload(file, form.querySelector('input[name="title"]').value);
      await api("/portfolio", { method: "POST", body: payload });
      toast("Portfolio photo uploaded.");
      renderPortfolio(container);
    } catch (err) {
      toast(err.message, true);
    }
  });

  container.querySelectorAll(".del-port-btn").forEach(btn => {
    btn.addEventListener("click", async () => {
      await api(`/portfolio/${btn.dataset.id}`, { method: "DELETE" });
      toast("Photo removed.");
      renderPortfolio(container);
    });
  });
}

export async function renderAnalytics(container) {
  const data = await api("/workspace/analytics");
  const s = data.summary || {};
  const months = data.months || [];
  container.innerHTML = `
    <div class="stack">
      <h1 class="page-title">Worker Analytics</h1>
      <div class="stat-grid">
        <div class="stat-card"><div class="stat-label">Completed Jobs</div><div class="stat-value">${s.completed || 0}</div></div>
        <div class="stat-card"><div class="stat-label">Estimated Earnings</div><div class="stat-value">${fmtMoney(s.estimatedEarnings)}</div></div>
        <div class="stat-card"><div class="stat-label">Average Rating</div><div class="stat-value">★ ${Number(s.rating || 0).toFixed(1)}</div></div>
        <div class="stat-card"><div class="stat-label">Reviews</div><div class="stat-value">${s.reviewCount || 0}</div></div>
      </div>
      <div class="panel stack">
        <h2 style="margin:0;font-size:17px;">Monthly Performance (Last 12 Months)</h2>
        <div class="table-wrap">
          <table class="data-table">
            <thead><tr><th>Month</th><th>Total Requests</th><th>Completed</th><th>Estimated Earnings</th></tr></thead>
            <tbody>
              ${months.length === 0 ? `<tr><td colspan="4" class="muted">No bookings recorded yet.</td></tr>` : months.map(m => `
                <tr><td>${esc(m.month)}</td><td>${m.requests}</td><td>${m.completed}</td><td><strong>${fmtMoney(m.estimate)}</strong></td></tr>
              `).join("")}
            </tbody>
          </table>
        </div>
      </div>
    </div>
  `;
}

export async function renderWorkerVerification(container) {
  const history = await api("/verification/mine");
  const latest = history[0]?.status || "not_submitted";
  const canSubmit = latest === "not_submitted" || latest === "rejected";

  container.innerHTML = `
    <div class="stack">
      <div class="row-between">
        <h1 class="page-title">Identity &amp; Trade Verification</h1>
        ${statusBadge(latest)}
      </div>

      ${canSubmit ? `
        <form id="verif-form" class="panel stack">
          <h2 style="margin:0;font-size:17px;">Submit Verification Documents</h2>
          <p class="muted" style="margin:0;">Upload your Government ID and Trade Certificate (PNG, JPG, WebP, or PDF up to 10 MB each).</p>
          <div class="grid-2">
            <label class="field">Government ID
              <input name="governmentId" type="file" accept="image/*,application/pdf" required class="control" style="height:auto;padding:6px;" />
            </label>
            <label class="field">Professional Certificate
              <input name="certificate" type="file" accept="image/*,application/pdf" required class="control" style="height:auto;padding:6px;" />
            </label>
          </div>
          <div><button type="submit" class="btn">Submit for review</button></div>
        </form>
      ` : `<div class="panel">Your verification status is currently <strong>${esc(latest.replace("_", " "))}</strong>.</div>`}

      <div class="panel stack">
        <h2 style="margin:0;font-size:17px;">Submission History</h2>
        <div class="table-wrap">
          <table class="data-table">
            <thead><tr><th>ID</th><th>Status</th><th>Submitted</th><th>Reviewed</th><th>Reason</th></tr></thead>
            <tbody>
              ${history.length === 0 ? `<tr><td colspan="5" class="muted">No submissions yet.</td></tr>` : history.map(v => `
                <tr><td><code>${esc(v.id.slice(0, 8))}</code></td><td>${statusBadge(v.status)}</td><td>${fmtDate(v.createdAt)}</td><td>${fmtDate(v.reviewedAt)}</td><td>${esc(v.reason || "—")}</td></tr>
              `).join("")}
            </tbody>
          </table>
        </div>
      </div>
    </div>
  `;

  container.querySelector("#verif-form")?.addEventListener("submit", async (e) => {
    e.preventDefault();
    const form = e.target;
    const idFile = form.querySelector('input[name="governmentId"]').files[0];
    const certFile = form.querySelector('input[name="certificate"]').files[0];
    if (!idFile || !certFile) return;
    try {
      const [governmentId, certificate] = await Promise.all([
        fileToUploadPayload(idFile, "Government ID"),
        fileToUploadPayload(certFile, "Certificate"),
      ]);
      await api("/verification", { method: "POST", body: { governmentId, certificate } });
      toast("Verification submitted!");
      renderWorkerVerification(container);
    } catch (err) {
      toast(err.message, true);
    }
  });
}

export async function renderMessages(container, state, queryParams) {
  const convPage = await api("/messages/conversations?limit=50");
  const convs = convPage.items || [];
  let selectedId = queryParams.get("requestId") || convs[0]?.id || "";

  const drawThread = async () => {
    const msgs = selectedId ? await api(`/messages/requests/${selectedId}`) : [];
    if (selectedId) {
      try { await api(`/messages/requests/${selectedId}/read`, { method: "PUT" }); } catch {}
    }
    const ordered = [...msgs].reverse();

    container.innerHTML = `
      <div class="stack">
        <h1 class="page-title">Messages</h1>
        ${convs.length === 0 ? `<div class="panel">Conversations open once a service request is accepted.</div>` : `
          <div class="chat-split">
            <div class="panel stack" style="padding:12px;gap:6px;">
              ${convs.map(c => `
                <button class="side-link conv-pick-btn ${c.id === selectedId ? "active" : ""}" data-id="${c.id}" style="width:100%;text-align:left;border:none;background:${c.id === selectedId ? "var(--accent)" : "transparent"};justify-content:space-between;">
                  <span style="overflow:hidden;text-overflow:ellipsis;white-space:nowrap;">
                    <strong>${esc(c.otherName)}</strong><br/>
                    <span class="muted" style="font-size:11px;">${esc(c.title)}</span>
                  </span>
                  ${c.unread > 0 ? `<span class="badge">${c.unread}</span>` : ""}
                </button>
              `).join("")}
            </div>
            <div class="panel stack" style="justify-content:space-between;">
              <div class="stack" style="max-height:380px;overflow-y:auto;gap:10px;">
                ${ordered.length === 0 ? `<p class="muted">No messages yet.</p>` : ordered.map(m => {
                  const mine = m.senderId === state.user.id;
                  return `
                    <div class="chat-bubble ${mine ? "mine" : ""}">
                      <div style="font-size:11px;opacity:0.8;">${esc(mine ? "You" : m.senderName)} · ${fmtDate(m.createdAt)}</div>
                      <div>${esc(m.body)}</div>
                    </div>
                  `;
                }).join("")}
              </div>
              <form id="msg-send-form" class="row" style="border-top:1px solid var(--border);padding-top:12px;">
                <input name="body" required maxlength="2000" class="control" style="flex:1;" placeholder="Write a message..." />
                <button type="submit" class="btn">Send</button>
              </form>
            </div>
          </div>
        `}
      </div>
    `;

    container.querySelectorAll(".conv-pick-btn").forEach(btn => {
      btn.addEventListener("click", () => { selectedId = btn.dataset.id; drawThread(); });
    });

    container.querySelector("#msg-send-form")?.addEventListener("submit", async (e) => {
      e.preventDefault();
      const body = String(new FormData(e.target).get("body") || "").trim();
      if (!body || !selectedId) return;
      await api(`/messages/requests/${selectedId}`, { method: "POST", body: { body } });
      drawThread();
    });
  };
  await drawThread();
}

export async function renderProfile(container, state, navigate) {
  const data = await api("/account");
  const u = data.user;
  const w = data.worker;
  const categories = u.role === "worker" ? await api("/categories") : [];
  let locSaved = false;
  if (u.role === "worker") {
    try { locSaved = (await api("/account/service-location")).saved; } catch {}
  }

  container.innerHTML = `
    <div class="stack">
      <h1 class="page-title">${u.role === "admin" ? "Admin Account Settings" : "Profile & Account Settings"}</h1>

      <div class="grid-2">
        <form id="profile-form" class="panel stack">
          <h2 style="margin:0;font-size:17px;">Account Details</h2>
          <label class="field">Full name <input name="fullName" required minlength="3" class="control" value="${esc(u.fullName)}" /></label>
          <label class="field">Email <input name="email" type="email" required class="control" value="${esc(u.email)}" /></label>
          <div class="grid-2">
            <label class="field">Phone <input name="phone" class="control" value="${esc(u.phone)}" /></label>
            <label class="field">City <input name="city" class="control" value="${esc(u.city)}" /></label>
          </div>
          ${u.role === "customer" ? `<label class="field">Address <input name="address" required class="control" value="${esc(u.address || "Addis Ababa")}" /></label>` : ""}
          ${w ? `
            <div class="grid-2">
              <label class="field">Primary trade
                <select name="categoryId" class="control">
                  ${categories.map(c => `<option value="${c.id}" ${c.id === w.categoryId ? "selected" : ""}>${esc(c.name)}</option>`).join("")}
                </select>
              </label>
              <label class="field">Experience (yrs) <input name="experience" type="number" min="0" max="80" class="control" value="${w.experience}" /></label>
            </div>
            <div class="grid-2">
              <label class="field">Hourly rate (ETB) <input name="rate" type="number" min="0" step="0.01" class="control" value="${esc(w.rate)}" /></label>
              <label class="field">Availability
                <select name="availability" class="control">
                  <option value="available" ${w.availability === "available" ? "selected" : ""}>Available</option>
                  <option value="busy" ${w.availability === "busy" ? "selected" : ""}>Busy</option>
                </select>
              </label>
            </div>
            <label class="field">Skills (comma separated) <input name="skills" class="control" value="${esc((w.skills || []).join(", "))}" /></label>
            <label class="field">Bio <textarea name="bio" maxlength="500" class="control">${esc(w.bio)}</textarea></label>
            <div class="row">
              <label><input type="checkbox" name="notifyRequests" ${w.notifyRequests ? "checked" : ""} /> Request notifications</label>
              <label><input type="checkbox" name="notifyMessages" ${w.notifyMessages ? "checked" : ""} /> Message notifications</label>
            </div>
          ` : ""}
          <div><button type="submit" class="btn">Save changes</button></div>
        </form>

        <div class="stack">
          <form id="avatar-form" class="panel stack">
            <h2 style="margin:0;font-size:17px;">Profile Photo</h2>
            <div class="row">
              ${u.avatar ? `<img class="avatar-img" src="/api/v1/media/${u.avatar}" alt="Avatar" />` : `<div class="avatar-img">${esc(u.fullName.slice(0, 2).toUpperCase())}</div>`}
              <input name="file" type="file" accept="image/png,image/jpeg,image/webp" required class="control" style="flex:1;height:auto;padding:6px;" />
              <button type="submit" class="btn btn-sm">Upload</button>
            </div>
          </form>

          ${u.role === "worker" ? `
            <div class="panel stack">
              <h2 style="margin:0;font-size:17px;">Service Location</h2>
              <p class="muted" style="margin:0;">Status: <strong>${locSaved ? "Service area saved (rounded to 2 decimals)" : "Not set"}</strong></p>
              <div class="row">
                <button id="set-loc-demo-btn" class="btn btn-outline btn-sm">Set Addis Ababa (9.01, 38.77)</button>
                <button id="set-loc-gps-btn" class="btn btn-outline btn-sm">Use my GPS</button>
                ${locSaved ? `<button id="clear-loc-btn" class="btn btn-danger btn-sm">Clear</button>` : ""}
              </div>
            </div>
          ` : ""}

          <form id="pw-form" class="panel stack">
            <h2 style="margin:0;font-size:17px;">Change Password</h2>
            <label class="field">Current password <input name="currentPassword" type="password" required class="control" /></label>
            <label class="field">New password <input name="password" type="password" minlength="8" required class="control" /></label>
            <div><button type="submit" class="btn btn-outline">Update password</button></div>
          </form>

          ${u.role !== "admin" ? `
            <form id="deact-form" class="panel stack">
              <h2 style="margin:0;font-size:17px;color:var(--danger);">Deactivate Account</h2>
              <label class="field">Confirm current password <input name="currentPassword" type="password" required class="control" /></label>
              <div><button type="submit" class="btn btn-danger btn-sm">Deactivate account</button></div>
            </form>
          ` : ""}
        </div>
      </div>
    </div>
  `;

  container.querySelector("#profile-form")?.addEventListener("submit", async (e) => {
    e.preventDefault();
    const form = e.target;
    const fd = new FormData(form);
    const body = {
      fullName: fd.get("fullName"),
      email: fd.get("email"),
      phone: fd.get("phone"),
      city: fd.get("city"),
      address: fd.get("address") || u.address,
    };
    if (w) {
      body.categoryId = fd.get("categoryId");
      body.experience = Number(fd.get("experience"));
      body.rate = Number(fd.get("rate"));
      body.availability = fd.get("availability");
      body.skills = String(fd.get("skills") || "").split(",").map(s => s.trim()).filter(Boolean);
      body.bio = fd.get("bio");
      body.notifyRequests = form.querySelector('input[name="notifyRequests"]').checked;
      body.notifyMessages = form.querySelector('input[name="notifyMessages"]').checked;
    }
    try {
      const updated = await api("/account", { method: "PUT", body });
      state.user = updated;
      setSession(updated);
      toast("Profile saved!");
    } catch (err) {
      toast(err.message, true);
    }
  });

  container.querySelector("#avatar-form")?.addEventListener("submit", async (e) => {
    e.preventDefault();
    const file = e.target.querySelector('input[name="file"]').files[0];
    if (!file) return;
    try {
      const payload = await fileToUploadPayload(file, "Avatar");
      await api("/account/avatar", { method: "PUT", body: payload });
      const refreshed = await api("/auth/me");
      state.user = refreshed;
      setSession(refreshed);
      toast("Avatar updated.");
      renderProfile(container, state, navigate);
    } catch (err) {
      toast(err.message, true);
    }
  });

  container.querySelector("#set-loc-demo-btn")?.addEventListener("click", async () => {
    await api("/account/service-location", { method: "PUT", body: { latitude: 9.01, longitude: 38.77 } });
    toast("Service location saved.");
    renderProfile(container, state, navigate);
  });

  container.querySelector("#set-loc-gps-btn")?.addEventListener("click", () => {
    navigator.geolocation?.getCurrentPosition(async (pos) => {
      await api("/account/service-location", { method: "PUT", body: { latitude: pos.coords.latitude, longitude: pos.coords.longitude } });
      toast("GPS service location saved.");
      renderProfile(container, state, navigate);
    }, () => toast("Unable to read GPS coordinates.", true));
  });

  container.querySelector("#clear-loc-btn")?.addEventListener("click", async () => {
    await api("/account/service-location", { method: "DELETE" });
    toast("Service location cleared.");
    renderProfile(container, state, navigate);
  });

  container.querySelector("#pw-form")?.addEventListener("submit", async (e) => {
    e.preventDefault();
    const fd = new FormData(e.target);
    try {
      await api("/account/password", { method: "PUT", body: { currentPassword: fd.get("currentPassword"), password: fd.get("password") } });
      clearSession();
      state.user = null;
      toast("Password changed. Please sign in again.");
      navigate("/login");
    } catch (err) {
      toast(err.message, true);
    }
  });

  container.querySelector("#deact-form")?.addEventListener("submit", async (e) => {
    e.preventDefault();
    try {
      await api("/account", { method: "DELETE", body: { currentPassword: new FormData(e.target).get("currentPassword") } });
      clearSession();
      state.user = null;
      toast("Account deactivated.");
      navigate("/");
    } catch (err) {
      toast(err.message, true);
    }
  });
}

export async function renderAdminAccounts(container, role) {
  let q = "";
  const draw = async () => {
    const qs = new URLSearchParams({ role, limit: "30" });
    if (q) qs.set("q", q);
    const data = await api(`/workspace/admin/accounts?${qs.toString()}`);
    container.innerHTML = `
      <div class="stack">
        <div class="row-between">
          <h1 class="page-title">${role === "worker" ? "Registered Professionals" : "Registered Customers"}</h1>
          <span class="muted">${data.total} accounts</span>
        </div>
        <form id="acct-search-form" class="panel row">
          <input name="q" class="control" style="max-width:300px;" value="${esc(q)}" placeholder="Search name or email..." />
          <button type="submit" class="btn">Search</button>
        </form>
        <div class="table-wrap">
          <table class="data-table">
            <thead><tr><th>Name</th><th>Email</th><th>Phone</th><th>City</th><th>Status</th><th></th></tr></thead>
            <tbody>
              ${(data.items || []).map(a => `
                <tr>
                  <td><strong>${esc(a.fullName)}</strong></td>
                  <td>${esc(a.email)}</td>
                  <td>${esc(a.phone)}</td>
                  <td>${esc(a.city)}</td>
                  <td>${statusBadge(a.active ? "available" : "cancelled")}</td>
                  <td><button class="btn btn-outline btn-sm acct-detail-btn" data-id="${a.id}">Inspect</button></td>
                </tr>
              `).join("")}
            </tbody>
          </table>
        </div>
        <div id="acct-detail-slot"></div>
      </div>
    `;
    container.querySelector("#acct-search-form")?.addEventListener("submit", async (e) => {
      e.preventDefault();
      q = String(new FormData(e.target).get("q") || "").trim();
      await draw();
    });
    container.querySelectorAll(".acct-detail-btn").forEach(btn => {
      btn.addEventListener("click", async () => {
        const d = await api(`/workspace/admin/accounts/${btn.dataset.id}`);
        container.querySelector("#acct-detail-slot").innerHTML = `
          <div class="panel stack">
            <h2 style="margin:0;font-size:17px;">${esc(d.fullName)} (${esc(d.role)})</h2>
            <div class="grid-3" style="font-size:13px;">
              <div>Email: <strong>${esc(d.email)}</strong></div>
              <div>City: <strong>${esc(d.city)}</strong></div>
              <div>Total Jobs: <strong>${d.jobs}</strong></div>
              ${d.category ? `<div>Trade: <strong>${esc(d.category)}</strong></div>` : ""}
              ${d.verification ? `<div>Verification: ${statusBadge(d.verification)}</div>` : ""}
              <div>Created: <strong>${fmtDate(d.createdAt)}</strong></div>
            </div>
          </div>
        `;
      });
    });
  };
  await draw();
}

export async function renderAdminVerifications(container, navigate, detailId = null) {
  if (detailId) {
    const v = await api(`/verification/${detailId}`);
    container.innerHTML = `
      <div class="stack">
        <div class="row-between">
          <div>
            <h1 class="page-title">Verification Review: ${esc(v.workerName)}</h1>
            <p class="muted" style="margin:4px 0 0;">Submitted ${fmtDate(v.createdAt)}</p>
          </div>
          <div class="row">
            ${statusBadge(v.status)}
            <a href="/admin/verification-requests" data-link="/admin/verification-requests" class="btn btn-outline btn-sm">Back to queue</a>
          </div>
        </div>

        <div class="panel stack">
          <h2 style="margin:0;font-size:17px;">Submitted Evidence (${(v.files || []).length})</h2>
          <div id="verif-files" class="grid-2"></div>
        </div>

        ${["pending", "in_review"].includes(v.status) ? `
          <div class="panel stack">
            <h2 style="margin:0;font-size:17px;">Reviewer Decision</h2>
            <div class="row">
              ${v.status === "pending" ? `<button id="v-inreview" class="btn btn-outline">Mark In Review</button>` : ""}
              <button id="v-approve" class="btn">Approve Verification</button>
            </div>
            <form id="v-reject-form" class="row" style="padding-top:10px;border-top:1px solid var(--border);">
              <input name="reason" required maxlength="500" class="control" style="flex:1;" placeholder="Rejection reason (required if rejecting)..." />
              <button type="submit" class="btn btn-danger">Reject</button>
            </form>
          </div>
        ` : `<div class="panel">Final decision recorded${v.reason ? `: <strong>${esc(v.reason)}</strong>` : "."}</div>`}
      </div>
    `;

    const filesHolder = container.querySelector("#verif-files");
    for (const f of v.files || []) {
      const card = document.createElement("div");
      card.className = "panel stack";
      card.innerHTML = `<strong>${esc(f.purpose.replace("_", " "))}</strong><span class="muted">${esc(f.mime)}</span>`;
      try {
        const url = await fetchProtectedMediaUrl(f.id);
        if (f.mime === "application/pdf") {
          const link = document.createElement("a");
          link.href = url;
          link.target = "_blank";
          link.className = "btn btn-outline btn-sm";
          link.textContent = "Open PDF";
          card.appendChild(link);
        } else {
          const img = document.createElement("img");
          img.src = url;
          img.style.cssText = "max-height:220px;object-fit:contain;border-radius:8px;border:1px solid var(--border);";
          card.appendChild(img);
        }
      } catch {}
      filesHolder.appendChild(card);
    }

    container.querySelector("#v-inreview")?.addEventListener("click", async () => {
      await api(`/verification/${detailId}`, { method: "PATCH", body: { status: "in_review" } });
      toast("Marked in review.");
      renderAdminVerifications(container, navigate, detailId);
    });
    container.querySelector("#v-approve")?.addEventListener("click", async () => {
      await api(`/verification/${detailId}`, { method: "PATCH", body: { status: "approved" } });
      toast("Worker approved!");
      renderAdminVerifications(container, navigate, detailId);
    });
    container.querySelector("#v-reject-form")?.addEventListener("submit", async (e) => {
      e.preventDefault();
      await api(`/verification/${detailId}`, {
        method: "PATCH",
        body: { status: "rejected", reason: new FormData(e.target).get("reason") }
      });
      toast("Verification rejected.");
      renderAdminVerifications(container, navigate, detailId);
    });
    return;
  }

  let statusFilter = "";
  const draw = async () => {
    const qs = new URLSearchParams({ limit: "30" });
    if (statusFilter) qs.set("status", statusFilter);
    const data = await api(`/verification?${qs.toString()}`);
    container.innerHTML = `
      <div class="stack">
        <div class="row-between">
          <h1 class="page-title">Verification Requests</h1>
          <select id="verif-status-sel" class="control" style="width:180px;">
            <option value="">All statuses</option>
            ${["pending", "in_review", "approved", "rejected"].map(s => `<option value="${s}" ${statusFilter === s ? "selected" : ""}>${esc(t(s))}</option>`).join("")}
          </select>
        </div>
        <div class="table-wrap">
          <table class="data-table">
            <thead><tr><th>Professional</th><th>Status</th><th>Submitted</th><th></th></tr></thead>
            <tbody>
              ${(data.items || []).map(v => `
                <tr>
                  <td><strong>${esc(v.workerName)}</strong></td>
                  <td>${statusBadge(v.status)}</td>
                  <td>${fmtDate(v.createdAt)}</td>
                  <td><a href="/admin/verification-requests/${v.id}" data-link="/admin/verification-requests/${v.id}" class="btn btn-outline btn-sm">Review</a></td>
                </tr>
              `).join("")}
            </tbody>
          </table>
        </div>
      </div>
    `;
    container.querySelector("#verif-status-sel")?.addEventListener("change", (e) => {
      statusFilter = e.target.value;
      draw();
    });
  };
  await draw();
}
