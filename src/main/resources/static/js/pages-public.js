import { api, esc, fmtDate, fmtMoney, setSession, statusBadge, toast } from "./api.js?v=5";
import { t } from "./i18n.js?v=5";

const FEATURED_TRADES = [
  "Electrician", "Plumber", "Carpenter", "Painter", "Cleaner", "Solar Technician"
];

export async function renderHome(container, state, navigate) {
  const [categories, workersPage] = await Promise.all([
    api("/categories"),
    api("/workers?sort=rating&limit=6")
  ]);
  const workers = workersPage.items || [];
  let showAllTrades = false;

  const draw = () => {
    const visibleCats = showAllTrades ? categories : categories.slice(0, 6);
    container.innerHTML = `
      <div class="stack" style="gap:28px;">
        <section class="hero-grid">
          <div class="hero-body">
            <h1 class="hero-title">${esc(t("Find the right professional for your project"))}</h1>
            <p style="margin:0;opacity:0.9;max-width:520px;">
              ${esc(t("Compare local professionals, see their past work and reviews, and request a service when you’re ready."))}
            </p>
            <form id="hero-search-form" class="hero-search">
              <input name="q" placeholder="${esc(t("Trade, skill, or professional"))}" aria-label="${esc(t("Search"))}" />
              <button class="btn" type="submit">${esc(t("Search"))}</button>
            </form>
            <div class="row" style="font-size:13px;gap:18px;">
              <span>✓ ${esc(t("Verified professionals"))}</span>
              <a href="/workers" data-link="/workers" style="text-decoration:underline;">📍 ${esc(t("Browse nearby"))}</a>
              <a href="/api-tester" data-link="/api-tester" style="text-decoration:underline;">⚡ ${esc(t("API Tester"))} (REST & SOAP)</a>
            </div>
          </div>
          <div class="hero-image" style="background-image:url('/assets/marketplace-hero.jpg');"></div>
        </section>

        <section class="stack">
          <div class="row-between">
            <h2 style="margin:0;font-size:20px;">${esc(t("Browse by trade"))}</h2>
            <button id="toggle-trades-btn" class="btn btn-outline btn-sm">
              ${showAllTrades ? "Show fewer trades" : `Show all ${categories.length} trades`}
            </button>
          </div>
          <div class="grid-3" style="grid-template-columns:repeat(auto-fill,minmax(190px,1fr));">
            ${visibleCats.map(c => `
              <a href="/workers?categoryId=${c.id}" data-link="/workers?categoryId=${c.id}" class="green-card">
                <div style="font-weight:700;color:var(--primary);">${esc(t(c.name))}</div>
                <div class="muted" style="font-size:12px;margin-top:4px;">Browse verified pros →</div>
              </a>
            `).join("")}
          </div>
        </section>

        <section class="stack">
          <div class="row-between">
            <h2 style="margin:0;font-size:20px;">${esc(t("Featured professionals"))}</h2>
            <a href="/workers" data-link="/workers" class="btn btn-outline btn-sm">Browse all →</a>
          </div>
          <div class="cards-grid">
            ${workers.map(w => workerCardHtml(w, false)).join("")}
          </div>
        </section>

        <section class="panel row-between">
          <div>
            <h2 style="margin:0 0 4px;font-size:18px;">${esc(t("Offer your services"))}</h2>
            <p class="muted" style="margin:0;">Create a professional profile and receive requests from customers.</p>
          </div>
          <a href="/register-worker" data-link="/register-worker" class="btn btn-outline">${esc(t("Join as a professional"))} →</a>
        </section>
      </div>
    `;

    container.querySelector("#hero-search-form")?.addEventListener("submit", (e) => {
      e.preventDefault();
      const q = new FormData(e.target).get("q") || "";
      navigate(`/workers?q=${encodeURIComponent(q)}`);
    });
    container.querySelector("#toggle-trades-btn")?.addEventListener("click", () => {
      showAllTrades = !showAllTrades;
      draw();
    });
  };
  draw();
}

export function workerCardHtml(w, isFav = false, showFavBtn = false) {
  const cover = w.portfolioImage
    ? `<img class="worker-cover" src="/api/v1/media/${w.portfolioImage}" alt="${esc(w.fullName)}" />`
    : `<div class="worker-cover" style="display:grid;place-items:center;color:var(--primary);font-weight:700;">${esc(w.category)}</div>`;
  const avatar = w.avatar
    ? `<img class="avatar-img" src="/api/v1/media/${w.avatar}" alt="${esc(w.fullName)}" />`
    : `<div class="avatar-img">${esc((w.fullName || "?").slice(0, 2).toUpperCase())}</div>`;
  return `
    <article class="service-card">
      ${cover}
      <div class="service-card-body">
        <div class="row-between">
          <div class="row">
            ${avatar}
            <div>
              <div style="font-weight:700;">${esc(w.fullName)}</div>
              <div class="muted" style="font-size:12px;">${esc(t(w.category))} · ${esc(w.city)}</div>
            </div>
          </div>
          ${statusBadge(w.availability)}
        </div>
        <div class="row" style="font-size:12px;">
          <span class="badge badge-gold">★ ${Number(w.rating || 0).toFixed(1)} (${w.reviewCount || 0})</span>
          <span class="muted">${w.experience} yrs · ${w.completed} jobs</span>
          ${w.distanceKm !== null && w.distanceKm !== undefined ? `<span class="badge">${w.distanceKm} km away</span>` : ""}
        </div>
        <div class="row" style="gap:4px;">
          ${(w.skills || []).slice(0, 3).map(s => `<span class="badge">${esc(s)}</span>`).join("")}
        </div>
        <div class="row-between service-card-footer">
          <div><strong>${fmtMoney(w.rate)}</strong> <span class="muted">/ hr</span></div>
          <div class="row">
            ${showFavBtn ? `<button class="btn btn-outline btn-sm fav-toggle-btn" data-worker-id="${w.id}">${isFav ? "♥ Saved" : "♡ Save"}</button>` : ""}
            <a href="/workers/${w.id}" data-link="/workers/${w.id}" class="btn btn-sm">${esc(t("View profile"))}</a>
          </div>
        </div>
      </div>
    </article>
  `;
}

export async function renderDirectory(container, state, navigate, queryParams) {
  const categories = await api("/categories");
  let favIds = [];
  if (state.user?.role === "customer") {
    try { favIds = await api("/favorites/ids"); } catch {}
  }

  let filters = {
    q: queryParams.get("q") || "",
    city: queryParams.get("city") || "",
    categoryId: queryParams.get("categoryId") || "",
    availability: queryParams.get("availability") || "",
    sort: queryParams.get("sort") || "rating",
    page: Number(queryParams.get("page") || 1),
    latitude: null,
    longitude: null,
    radius: 15,
  };

  const loadAndDraw = async () => {
    let data;
    if (filters.latitude !== null && filters.longitude !== null) {
      data = await api("/workers/nearby", {
        method: "POST",
        body: {
          latitude: filters.latitude,
          longitude: filters.longitude,
          radius: Number(filters.radius),
          q: filters.q || undefined,
          city: filters.city || undefined,
          categoryId: filters.categoryId || undefined,
          availability: filters.availability || undefined,
          page: filters.page,
          limit: 12,
        }
      });
    } else {
      const qs = new URLSearchParams();
      if (filters.q) qs.set("q", filters.q);
      if (filters.city) qs.set("city", filters.city);
      if (filters.categoryId) qs.set("categoryId", filters.categoryId);
      if (filters.availability) qs.set("availability", filters.availability);
      qs.set("sort", filters.sort);
      qs.set("page", String(filters.page));
      qs.set("limit", "12");
      data = await api(`/workers?${qs.toString()}`);
    }

    const totalPages = Math.max(1, Math.ceil((data.total || 0) / 12));
    container.innerHTML = `
      <div class="stack">
        <div class="row-between">
          <div>
            <h1 class="page-title">${esc(t("Find professionals"))}</h1>
            <p class="muted" style="margin:4px 0 0;">${data.total} verified professionals available</p>
          </div>
          <div class="row">
            <button id="geo-me-btn" class="btn btn-outline btn-sm">📍 ${esc(t("Use my location"))}</button>
            <button id="geo-demo-btn" class="btn btn-outline btn-sm">🗺 ${esc(t("Try Addis Ababa demo"))}</button>
            ${filters.latitude !== null ? `<button id="geo-clear-btn" class="btn btn-danger btn-sm">Clear location</button>` : ""}
          </div>
        </div>

        <form id="dir-filter-form" class="panel grid-4" style="align-items:end;">
          <label class="field">Search
            <input name="q" class="control" value="${esc(filters.q)}" placeholder="Skill, trade, or name" />
          </label>
          <label class="field">Trade
            <select name="categoryId" class="control">
              <option value="">All trades</option>
              ${categories.map(c => `<option value="${c.id}" ${filters.categoryId === c.id ? "selected" : ""}>${esc(t(c.name))}</option>`).join("")}
            </select>
          </label>
          <label class="field">City / Availability
            <div class="row" style="gap:6px;">
              <input name="city" class="control" style="flex:1;" value="${esc(filters.city)}" placeholder="City" />
              <select name="availability" class="control" style="width:110px;">
                <option value="">Any</option>
                <option value="available" ${filters.availability === "available" ? "selected" : ""}>Available</option>
                <option value="busy" ${filters.availability === "busy" ? "selected" : ""}>Busy</option>
              </select>
            </div>
          </label>
          <div class="row" style="gap:8px;">
            ${filters.latitude !== null
              ? `<label class="field" style="flex:1;">Radius (km)
                  <select name="radius" class="control">
                    ${[5, 10, 15, 25, 50, 100].map(r => `<option value="${r}" ${Number(filters.radius) === r ? "selected" : ""}>${r} km</option>`).join("")}
                  </select>
                </label>`
              : `<label class="field" style="flex:1;">Sort by
                  <select name="sort" class="control">
                    <option value="rating" ${filters.sort === "rating" ? "selected" : ""}>Highest rating</option>
                    <option value="jobs" ${filters.sort === "jobs" ? "selected" : ""}>Completed jobs</option>
                    <option value="price_asc" ${filters.sort === "price_asc" ? "selected" : ""}>Price: low to high</option>
                    <option value="price_desc" ${filters.sort === "price_desc" ? "selected" : ""}>Price: high to low</option>
                  </select>
                </label>`}
            <button type="submit" class="btn">Apply</button>
          </div>
        </form>

        ${filters.latitude !== null ? `
          <div class="panel" style="background:var(--accent);">
            Showing professionals within <strong>${filters.radius} km</strong> of (${filters.latitude.toFixed(2)}, ${filters.longitude.toFixed(2)}), sorted nearest first.
          </div>
        ` : ""}

        ${(data.items || []).length === 0
          ? `<div class="panel">No professionals match your filters. Try clearing filters or widening the search radius.</div>`
          : `<div class="cards-grid">${data.items.map(w => workerCardHtml(w, favIds.includes(w.id), state.user?.role === "customer")).join("")}</div>`
        }

        <div class="row-between">
          <span class="muted">Page ${filters.page} of ${totalPages}</span>
          <div class="row">
            <button id="prev-page-btn" class="btn btn-outline btn-sm" ${filters.page <= 1 ? "disabled" : ""}>Previous</button>
            <button id="next-page-btn" class="btn btn-outline btn-sm" ${filters.page >= totalPages ? "disabled" : ""}>Next</button>
          </div>
        </div>
      </div>
    `;

    container.querySelector("#dir-filter-form")?.addEventListener("submit", async (e) => {
      e.preventDefault();
      const fd = new FormData(e.target);
      filters.q = String(fd.get("q") || "").trim();
      filters.city = String(fd.get("city") || "").trim();
      filters.categoryId = String(fd.get("categoryId") || "");
      filters.availability = String(fd.get("availability") || "");
      if (fd.get("sort")) filters.sort = String(fd.get("sort"));
      if (fd.get("radius")) filters.radius = Number(fd.get("radius"));
      filters.page = 1;
      await loadAndDraw();
    });

    container.querySelector("#geo-demo-btn")?.addEventListener("click", async () => {
      filters.latitude = 9.01;
      filters.longitude = 38.77;
      filters.page = 1;
      await loadAndDraw();
    });

    container.querySelector("#geo-me-btn")?.addEventListener("click", () => {
      if (!navigator.geolocation) {
        toast("Geolocation is unavailable in this browser.", true);
        return;
      }
      navigator.geolocation.getCurrentPosition(
        async (pos) => {
          filters.latitude = pos.coords.latitude;
          filters.longitude = pos.coords.longitude;
          filters.page = 1;
          await loadAndDraw();
        },
        () => toast("Could not access location permission.", true)
      );
    });

    container.querySelector("#geo-clear-btn")?.addEventListener("click", async () => {
      filters.latitude = null;
      filters.longitude = null;
      filters.page = 1;
      await loadAndDraw();
    });

    container.querySelector("#prev-page-btn")?.addEventListener("click", async () => {
      if (filters.page > 1) { filters.page--; await loadAndDraw(); }
    });
    container.querySelector("#next-page-btn")?.addEventListener("click", async () => {
      if (filters.page < totalPages) { filters.page++; await loadAndDraw(); }
    });

    container.querySelectorAll(".fav-toggle-btn").forEach(btn => {
      btn.addEventListener("click", async () => {
        const id = btn.dataset.workerId;
        const saved = favIds.includes(id);
        await api(`/favorites/${id}`, { method: saved ? "DELETE" : "PUT" });
        favIds = saved ? favIds.filter(x => x !== id) : [...favIds, id];
        toast(saved ? "Removed from favorites" : "Saved to favorites");
        await loadAndDraw();
      });
    });
  };
  await loadAndDraw();
}

export async function renderWorkerProfile(container, state, navigate, workerId) {
  const data = await api(`/workers/${workerId}`);
  const w = data.worker;
  const reviews = data.reviews || [];
  const portfolio = data.portfolio || [];
  let isFav = false;
  if (state.user?.role === "customer") {
    try { isFav = (await api("/favorites/ids")).includes(workerId); } catch {}
  }

  const avatar = w.avatar
    ? `<img class="avatar-img" style="width:72px;height:72px;" src="/api/v1/media/${w.avatar}" alt="${esc(w.fullName)}" />`
    : `<div class="avatar-img" style="width:72px;height:72px;font-size:22px;">${esc(w.fullName.slice(0, 2).toUpperCase())}</div>`;

  const bookTarget = state.user?.role === "customer"
    ? `/customer/requests/new/${w.id}`
    : `/login`;

  container.innerHTML = `
    <div class="stack">
      <div class="panel row-between">
        <div class="row" style="gap:16px;">
          ${avatar}
          <div>
            <div class="row">
              <h1 class="page-title">${esc(w.fullName)}</h1>
              ${statusBadge(w.availability)}
            </div>
            <div class="muted">${esc(t(w.category))} · ${esc(w.city)} · ${w.experience} years experience · ${w.completed} completed jobs</div>
            <div class="row" style="margin-top:6px;">
              <span class="badge badge-gold">★ ${Number(w.rating || 0).toFixed(1)} (${w.reviewCount} reviews)</span>
              <strong>${fmtMoney(w.rate)} / hour</strong>
            </div>
          </div>
        </div>
        <div class="row">
          ${state.user?.role === "customer" ? `<button id="prof-fav-btn" class="btn btn-outline">${isFav ? "♥ Saved" : "♡ Save"}</button>` : ""}
          ${w.availability === "available"
            ? `<a href="${bookTarget}" data-link="${bookTarget}" class="btn">${esc(t("Request a service"))}</a>`
            : `<button class="btn" disabled>Currently busy</button>`}
        </div>
      </div>

      <div class="grid-2">
        <div class="panel stack">
          <h2 style="margin:0;font-size:18px;">About</h2>
          <p style="margin:0;white-space:pre-line;">${esc(w.bio)}</p>
          <div>
            <h3 style="margin:0 0 8px;font-size:15px;">Skills</h3>
            <div class="row">${(w.skills || []).map(s => `<span class="badge">${esc(s)}</span>`).join("")}</div>
          </div>
        </div>

        <div class="panel stack">
          <h2 style="margin:0;font-size:18px;">Portfolio (${portfolio.length})</h2>
          ${portfolio.length === 0 ? `<p class="muted">No portfolio photos uploaded yet.</p>` : `
            <div class="portfolio-grid">
              ${portfolio.map(p => `
                <div class="service-card">
                  <img class="worker-cover" style="height:150px;" src="/api/v1/media/${p.id}" alt="${esc(p.title)}" />
                  <div class="row-between" style="padding:10px 12px;">
                    <span style="font-size:12.5px;font-weight:600;">${esc(p.title || "Project photo")}</span>
                    <a href="/api/v1/media/${p.id}" target="_blank" class="muted" style="font-size:11.5px;text-decoration:underline;">Open ↗</a>
                  </div>
                </div>
              `).join("")}
            </div>
          `}
        </div>
      </div>

      <section class="panel stack">
        <div class="row-between">
          <div>
            <h2 style="margin:0;font-size:18px;">Customer Reviews (${reviews.length})</h2>
            <p class="muted" style="margin:2px 0 0;font-size:12.5px;">Verified feedback from completed bookings</p>
          </div>
          <span class="badge badge-gold">★ ${Number(w.rating || 0).toFixed(1)} out of 5</span>
        </div>

        ${reviews.length === 0 ? `<p class="muted" style="margin:0;">No reviews yet.</p>` : `
          <div class="reviews-summary">
            <div class="row" style="gap:14px;">
              <div class="reviews-score-big">${Number(w.rating || 0).toFixed(1)}</div>
              <div>
                <div style="color:var(--secondary);font-size:16px;letter-spacing:1px;">
                  ${"★".repeat(Math.round(w.rating || 0))}${"☆".repeat(5 - Math.round(w.rating || 0))}
                </div>
                <div class="muted" style="font-size:12px;">Based on ${w.reviewCount || reviews.length} review${(w.reviewCount || reviews.length) === 1 ? "" : "s"}</div>
              </div>
            </div>
            <div class="rating-bars">
              ${[5, 4, 3, 2, 1].map(star => {
                const count = reviews.filter(r => r.rating === star).length;
                const pct = reviews.length ? Math.round((count / reviews.length) * 100) : 0;
                return `
                  <div class="rating-bar-row">
                    <span style="width:26px;">${star} ★</span>
                    <div class="rating-bar-track"><div class="rating-bar-fill" style="width:${pct}%;"></div></div>
                    <span style="width:24px;text-align:right;">${count}</span>
                  </div>
                `;
              }).join("")}
            </div>
          </div>

          <div class="cards-grid">
            ${reviews.map(r => {
              const initials = esc((r.customerName || "C").split(" ").map(p => p[0] || "").join("").slice(0, 2).toUpperCase());
              return `
                <article class="review-card">
                  <div class="row-between">
                    <div class="row">
                      <div class="avatar-img" style="width:38px;height:38px;font-size:13px;">${initials}</div>
                      <div>
                        <div style="font-weight:700;font-size:13.5px;">${esc(r.customerName)}</div>
                        <div class="muted" style="font-size:11.5px;">${fmtDate(r.createdAt)}</div>
                      </div>
                    </div>
                    <span class="badge badge-gold">${"★".repeat(r.rating)}${"☆".repeat(5 - r.rating)}</span>
                  </div>
                  <blockquote class="review-quote">
                    ${esc(r.comment || "Completed job rated positively.")}
                  </blockquote>
                  <div class="row-between" style="font-size:11.5px;">
                    <span class="badge badge-success">✓ Verified job</span>
                    <span class="muted">${r.rating}.0 / 5.0</span>
                  </div>
                </article>
              `;
            }).join("")}
          </div>
        `}
      </section>
    </div>
  `;

  container.querySelector("#prof-fav-btn")?.addEventListener("click", async () => {
    await api(`/favorites/${workerId}`, { method: isFav ? "DELETE" : "PUT" });
    toast(isFav ? "Removed from favorites" : "Saved to favorites");
    renderWorkerProfile(container, state, navigate, workerId);
  });
}

export async function renderLogin(container, state, navigate) {
  let demo = { enabled: false, accounts: [], defaultPassword: "" };
  try { demo = await api("/auth/demo-config"); } catch {}

  container.innerHTML = `
    <div style="max-width:460px;margin:24px auto;" class="stack">
      <div class="panel stack">
        <div>
          <h1 class="page-title">${esc(t("Sign in"))}</h1>
          <p class="muted" style="margin:4px 0 0;">Access your Skill Connect workspace.</p>
        </div>
        <form id="login-form" class="stack">
          <label class="field">Email
            <input id="login-email" name="email" type="email" required class="control" placeholder="name@example.com" />
          </label>
          <label class="field">Password
            <input id="login-password" name="password" type="password" required class="control" />
          </label>
          <div class="row-between">
            <a href="/forgot-password" data-link="/forgot-password" class="muted" style="text-decoration:underline;">Forgot password?</a>
            <button type="submit" class="btn">${esc(t("Sign in"))}</button>
          </div>
        </form>
        <div style="border-top:1px solid var(--border);padding-top:12px;" class="row-between">
          <span class="muted">New to Skill Connect?</span>
          <a href="/register" data-link="/register" class="btn btn-outline btn-sm">Create account</a>
        </div>
      </div>

      ${demo.enabled ? `
        <div class="panel stack">
          <div>
            <strong>Demo accounts</strong>
            <p class="muted" style="margin:2px 0 0;font-size:12px;">Click a role to fill credentials, then click Sign in.</p>
          </div>
          <div class="grid-2" style="gap:8px;">
            ${demo.accounts.map(a => `
              <button type="button" class="btn btn-outline btn-sm demo-fill-btn" data-email="${esc(a.email)}">${esc(a.label)}</button>
            `).join("")}
          </div>
        </div>
      ` : ""}
    </div>
  `;

  container.querySelectorAll(".demo-fill-btn").forEach(btn => {
    btn.addEventListener("click", () => {
      container.querySelector("#login-email").value = btn.dataset.email;
      container.querySelector("#login-password").value = demo.defaultPassword;
    });
  });

  container.querySelector("#login-form")?.addEventListener("submit", async (e) => {
    e.preventDefault();
    const fd = new FormData(e.target);
    try {
      const res = await api("/auth/login", {
        method: "POST",
        body: { email: fd.get("email"), password: fd.get("password") }
      });
      setSession(res.user, res.token);
      state.user = res.user;
      toast(`Welcome back, ${res.user.fullName}`);
      navigate(`/${res.user.role}/dashboard`);
    } catch (err) {
      toast(err.message, true);
    }
  });
}

export async function renderRegisterChoice(container) {
  container.innerHTML = `
    <div style="max-width:720px;margin:24px auto;" class="stack">
      <h1 class="page-title">Join Skill Connect</h1>
      <div class="grid-2">
        <div class="panel stack">
          <h2 style="margin:0;font-size:18px;">Find a professional</h2>
          <p class="muted" style="margin:0;">Browse verified local trades, compare reviews, and manage service requests.</p>
          <a href="/register-customer" data-link="/register-customer" class="btn">Create customer account</a>
        </div>
        <div class="panel stack">
          <h2 style="margin:0;font-size:18px;">Offer my services</h2>
          <p class="muted" style="margin:0;">Publish your skills, portfolio, and receive direct service bookings.</p>
          <a href="/register-worker" data-link="/register-worker" class="btn btn-outline">Join as a professional</a>
        </div>
      </div>
    </div>
  `;
}

export async function renderRegisterForm(container, role, navigate) {
  const categories = role === "worker" ? await api("/categories") : [];
  container.innerHTML = `
    <div style="max-width:560px;margin:24px auto;" class="panel stack">
      <h1 class="page-title">${role === "worker" ? "Professional Registration" : "Customer Registration"}</h1>
      <form id="reg-form" class="stack">
        <div class="grid-2">
          <label class="field">Full name <input name="fullName" required minlength="3" class="control" /></label>
          <label class="field">Email <input name="email" type="email" required class="control" /></label>
        </div>
        <div class="grid-2">
          <label class="field">Phone <input name="phone" required class="control" placeholder="09..." /></label>
          <label class="field">City <input name="city" required class="control" value="Addis Ababa" /></label>
        </div>
        ${role === "worker" ? `
          <div class="grid-2">
            <label class="field">Primary trade
              <select name="categoryId" required class="control">
                <option value="">Choose a trade</option>
                ${categories.map(c => `<option value="${c.id}">${esc(t(c.name))}</option>`).join("")}
              </select>
            </label>
            <label class="field">Years of experience
              <input name="experience" type="number" min="0" max="80" required class="control" value="3" />
            </label>
          </div>
          <label class="field">Skills (comma separated)
            <input name="skills" required class="control" placeholder="Lighting, Wiring repairs, Fixture installation" />
          </label>
          <label class="field">Professional bio (min 20 characters)
            <textarea name="bio" required minlength="20" maxlength="500" class="control" placeholder="Describe your experience and work approach..."></textarea>
          </label>
        ` : ""}
        <div class="grid-2">
          <label class="field">Password (min 8 chars) <input name="password" type="password" minlength="8" required class="control" /></label>
          <label class="field">Confirm password <input name="confirmPassword" type="password" minlength="8" required class="control" /></label>
        </div>
        <div class="row-between">
          <a href="/login" data-link="/login" class="muted" style="text-decoration:underline;">Already have an account?</a>
          <button type="submit" class="btn">Create account</button>
        </div>
      </form>
    </div>
  `;

  container.querySelector("#reg-form")?.addEventListener("submit", async (e) => {
    e.preventDefault();
    const fd = new FormData(e.target);
    const body = {
      role,
      fullName: fd.get("fullName"),
      email: fd.get("email"),
      phone: fd.get("phone"),
      city: fd.get("city"),
      password: fd.get("password"),
      confirmPassword: fd.get("confirmPassword"),
    };
    if (role === "worker") {
      body.categoryId = fd.get("categoryId");
      body.experience = Number(fd.get("experience"));
      body.skills = String(fd.get("skills") || "").split(",").map(s => s.trim()).filter(Boolean);
      body.bio = fd.get("bio");
    }
    try {
      await api("/auth/register", { method: "POST", body });
      toast("Account created! Please sign in.");
      navigate("/login");
    } catch (err) {
      toast(err.message, true);
    }
  });
}

export function renderForgotPassword(container) {
  container.innerHTML = `
    <div style="max-width:440px;margin:24px auto;" class="panel stack">
      <h1 class="page-title">Reset Password</h1>
      <p class="muted" style="margin:0;">Enter your email address to receive a password reset link (requires configured SMTP).</p>
      <form id="forgot-form" class="stack">
        <label class="field">Email <input name="email" type="email" required class="control" /></label>
        <div class="row-between">
          <a href="/login" data-link="/login" class="muted">Back to sign in</a>
          <button type="submit" class="btn">Send reset link</button>
        </div>
      </form>
    </div>
  `;
  container.querySelector("#forgot-form")?.addEventListener("submit", async (e) => {
    e.preventDefault();
    try {
      await api("/auth/forgot-password", { method: "POST", body: { email: new FormData(e.target).get("email") } });
      toast("If an active account matches this email, you will receive a reset link.");
    } catch (err) {
      toast(err.message, true);
    }
  });
}

export function renderResetPassword(container, navigate, queryParams) {
  const token = queryParams.get("token") || "";
  container.innerHTML = `
    <div style="max-width:440px;margin:24px auto;" class="panel stack">
      <h1 class="page-title">Choose New Password</h1>
      <form id="reset-form" class="stack">
        <label class="field">Reset Token <input name="token" value="${esc(token)}" required class="control" /></label>
        <label class="field">New Password <input name="password" type="password" minlength="8" required class="control" /></label>
        <button type="submit" class="btn">Save password</button>
      </form>
    </div>
  `;
  container.querySelector("#reset-form")?.addEventListener("submit", async (e) => {
    e.preventDefault();
    const fd = new FormData(e.target);
    try {
      await api("/auth/reset-password", { method: "POST", body: { token: fd.get("token"), password: fd.get("password") } });
      toast("Password updated. You can sign in now.");
      navigate("/login");
    } catch (err) {
      toast(err.message, true);
    }
  });
}
