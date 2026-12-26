import { esc, getToken, toast } from "./api.js?v=5";

const REST_PRESETS = [
  { label: "GET /health (Database & API readiness)", method: "GET", url: "/health", body: "" },
  { label: "GET /api/v1/categories (21 Trade Categories)", method: "GET", url: "/api/v1/categories", body: "" },
  { label: "GET /api/v1/workers (Directory Search)", method: "GET", url: "/api/v1/workers?sort=rating&limit=5", body: "" },
  {
    label: "POST /api/v1/workers/nearby (Addis Ababa 15 km)",
    method: "POST",
    url: "/api/v1/workers/nearby",
    body: JSON.stringify({ latitude: 9.01, longitude: 38.77, radius: 15, limit: 5 }, null, 2)
  },
  {
    label: "POST /api/v1/auth/login (Demo Customer Login)",
    method: "POST",
    url: "/api/v1/auth/login",
    body: JSON.stringify({ email: "demo-customer@example.test", password: "SkillConnectDemo2026!" }, null, 2)
  },
  { label: "GET /api/v1/workspace/dashboard (Auth Required)", method: "GET", url: "/api/v1/workspace/dashboard", body: "" },
  { label: "GET /api/v1/requests (Role-scoped Bookings)", method: "GET", url: "/api/v1/requests?limit=5", body: "" }
];

const SOAP_PRESETS = [
  {
    label: "GetCategoriesRequest (List all 21 categories)",
    xml: `<?xml version="1.0" encoding="UTF-8"?>
<soapenv:Envelope xmlns:soapenv="http://schemas.xmlsoap.org/soap/envelope/" xmlns:ws="http://skillconnect.com/ws">
  <soapenv:Header/>
  <soapenv:Body>
    <ws:GetCategoriesRequest/>
  </soapenv:Body>
</soapenv:Envelope>`
  },
  {
    label: "SearchWorkersRequest (Electricians in Addis Ababa)",
    xml: `<?xml version="1.0" encoding="UTF-8"?>
<soapenv:Envelope xmlns:soapenv="http://schemas.xmlsoap.org/soap/envelope/" xmlns:ws="http://skillconnect.com/ws">
  <soapenv:Header/>
  <soapenv:Body>
    <ws:SearchWorkersRequest>
      <ws:category>Electrician</ws:category>
      <ws:city>Addis Ababa</ws:city>
      <ws:limit>5</ws:limit>
    </ws:SearchWorkersRequest>
  </soapenv:Body>
</soapenv:Envelope>`
  },
  {
    label: "GetPlatformStatsRequest (Platform Aggregates)",
    xml: `<?xml version="1.0" encoding="UTF-8"?>
<soapenv:Envelope xmlns:soapenv="http://schemas.xmlsoap.org/soap/envelope/" xmlns:ws="http://skillconnect.com/ws">
  <soapenv:Header/>
  <soapenv:Body>
    <ws:GetPlatformStatsRequest/>
  </soapenv:Body>
</soapenv:Envelope>`
  },
  {
    label: "GetBookingStatusRequest (Seeded Booking Fixture)",
    xml: `<?xml version="1.0" encoding="UTF-8"?>
<soapenv:Envelope xmlns:soapenv="http://schemas.xmlsoap.org/soap/envelope/" xmlns:ws="http://skillconnect.com/ws">
  <soapenv:Header/>
  <soapenv:Body>
    <ws:GetBookingStatusRequest>
      <ws:bookingId>95e8c94d-7725-461d-bbe9-527f044a0102</ws:bookingId>
    </ws:GetBookingStatusRequest>
  </soapenv:Body>
</soapenv:Envelope>`
  }
];

export function renderApiTester(container) {
  let activeTab = "rest";

  const draw = () => {
    const token = getToken();
    container.innerHTML = `
      <div class="stack">
        <div class="row-between">
          <div>
            <h1 class="page-title">Web Services API Testing Interface</h1>
            <p class="muted" style="margin:4px 0 0;">Interactive REST (JSON) &amp; SOAP (XML/WSDL) testing console for Skill Connect.</p>
          </div>
          <div class="row">
            <a href="/swagger-ui.html" target="_blank" class="btn btn-outline btn-sm">OpenAPI / Swagger UI ↗</a>
            <a href="/ws/skillconnect.wsdl" target="_blank" class="btn btn-outline btn-sm">View WSDL ↗</a>
          </div>
        </div>

        <div class="row">
          <button id="tab-rest" class="btn ${activeTab === "rest" ? "" : "btn-outline"}">REST API Tester (JSON)</button>
          <button id="tab-soap" class="btn ${activeTab === "soap" ? "" : "btn-outline"}">SOAP Web Service Tester (XML)</button>
        </div>

        ${activeTab === "rest" ? `
          <div class="panel stack">
            <label class="field">Quick Endpoint Presets
              <select id="rest-preset" class="control">
                ${REST_PRESETS.map((p, i) => `<option value="${i}">${esc(p.label)}</option>`).join("")}
              </select>
            </label>
            <div class="row" style="gap:8px;">
              <select id="rest-method" class="control" style="width:120px;">
                ${["GET", "POST", "PUT", "PATCH", "DELETE"].map(m => `<option value="${m}">${m}</option>`).join("")}
              </select>
              <input id="rest-url" class="control" style="flex:1;" value="${esc(REST_PRESETS[0].url)}" />
              <button id="rest-send" class="btn">Send REST Request</button>
            </div>
            <label class="field">Authorization Bearer Token (auto-loaded from session if signed in)
              <input id="rest-token" class="control" value="${esc(token)}" placeholder="Optional 64-char hex bearer token" />
            </label>
            <label class="field">Request JSON Body
              <textarea id="rest-body" class="control" style="font-family:Consolas,monospace;font-size:12px;">${esc(REST_PRESETS[0].body)}</textarea>
            </label>
            <div class="row-between">
              <strong>Response</strong>
              <span id="rest-meta" class="muted">Ready</span>
            </div>
            <pre id="rest-output" class="code-box">Click "Send REST Request" to inspect live response...</pre>
          </div>
        ` : `
          <div class="panel stack">
            <label class="field">Quick SOAP Operation Presets (Endpoint: <code>POST /ws</code>)
              <select id="soap-preset" class="control">
                ${SOAP_PRESETS.map((p, i) => `<option value="${i}">${esc(p.label)}</option>`).join("")}
              </select>
            </label>
            <div class="row-between">
              <strong>SOAP XML Envelope</strong>
              <button id="soap-send" class="btn">Send SOAP Request</button>
            </div>
            <textarea id="soap-body" class="control" style="min-height:210px;font-family:Consolas,monospace;font-size:12px;">${esc(SOAP_PRESETS[0].xml)}</textarea>
            <div class="row-between">
              <strong>SOAP Response XML</strong>
              <span id="soap-meta" class="muted">Ready</span>
            </div>
            <pre id="soap-output" class="code-box">Click "Send SOAP Request" to invoke Spring-WS endpoint...</pre>
          </div>
        `}
      </div>
    `;

    container.querySelector("#tab-rest")?.addEventListener("click", () => { activeTab = "rest"; draw(); });
    container.querySelector("#tab-soap")?.addEventListener("click", () => { activeTab = "soap"; draw(); });

    if (activeTab === "rest") {
      const presetSel = container.querySelector("#rest-preset");
      const methodEl = container.querySelector("#rest-method");
      const urlEl = container.querySelector("#rest-url");
      const bodyEl = container.querySelector("#rest-body");
      const tokEl = container.querySelector("#rest-token");
      const outEl = container.querySelector("#rest-output");
      const metaEl = container.querySelector("#rest-meta");

      presetSel.addEventListener("change", () => {
        const p = REST_PRESETS[Number(presetSel.value)];
        methodEl.value = p.method;
        urlEl.value = p.url;
        bodyEl.value = p.body;
      });

      container.querySelector("#rest-send").addEventListener("click", async () => {
        const t0 = performance.now();
        try {
          const headers = {};
          if (tokEl.value.trim()) headers["Authorization"] = `Bearer ${tokEl.value.trim()}`;
          const opts = { method: methodEl.value, headers };
          if (!["GET", "DELETE"].includes(methodEl.value) && bodyEl.value.trim()) {
            headers["Content-Type"] = "application/json";
            opts.body = bodyEl.value;
          }
          const res = await fetch(urlEl.value, opts);
          const ms = Math.round(performance.now() - t0);
          metaEl.innerHTML = `<span class="badge ${res.ok ? "badge-success" : "badge-danger"}">HTTP ${res.status}</span> · ${ms} ms`;
          const text = await res.text();
          try {
            outEl.textContent = text ? JSON.stringify(JSON.parse(text), null, 2) : "(204 No Content)";
          } catch {
            outEl.textContent = text;
          }
        } catch (err) {
          toast(err.message, true);
        }
      });
    } else {
      const presetSel = container.querySelector("#soap-preset");
      const bodyEl = container.querySelector("#soap-body");
      const outEl = container.querySelector("#soap-output");
      const metaEl = container.querySelector("#soap-meta");

      presetSel.addEventListener("change", () => {
        bodyEl.value = SOAP_PRESETS[Number(presetSel.value)].xml;
      });

      container.querySelector("#soap-send").addEventListener("click", async () => {
        const t0 = performance.now();
        try {
          const res = await fetch("/ws", {
            method: "POST",
            headers: { "Content-Type": "text/xml; charset=utf-8" },
            body: bodyEl.value,
          });
          const ms = Math.round(performance.now() - t0);
          metaEl.innerHTML = `<span class="badge ${res.ok ? "badge-success" : "badge-danger"}">HTTP ${res.status}</span> · ${ms} ms`;
          const xmlText = await res.text();
          outEl.textContent = formatXml(xmlText);
        } catch (err) {
          toast(err.message, true);
        }
      });
    }
  };
  draw();
}

function formatXml(xml) {
  let formatted = "";
  const reg = /(>)(<)(\/*)/g;
  xml = xml.replace(reg, "$1\n$2$3");
  let pad = 0;
  for (const node of xml.split("\n")) {
    let indent = 0;
    if (node.match(/.+<\/\w[^>]*>$/)) indent = 0;
    else if (node.match(/^<\/\w/) && pad > 0) pad -= 1;
    else if (node.match(/^<\w[^>]*[^\/]>.*$/)) indent = 1;
    formatted += "  ".repeat(pad) + node + "\n";
    pad += indent;
  }
  return formatted.trim();
}
