/* Marriage Hall Booking System - front-end logic (vanilla JS + Fetch API).
   All data (bookings and the hall catalogue) comes from the Spring Boot REST API. */
(() => {
    "use strict";

    const API = "/api/v1/hall-bookings";

    const $ = (selector, root = document) => root.querySelector(selector);
    const $$ = (selector, root = document) => Array.from(root.querySelectorAll(selector));

    const money = new Intl.NumberFormat("en-IN", { style: "currency", currency: "INR", minimumFractionDigits: 2 });

    /* Hall (mantap) catalogue, loaded from GET /api/v1/hall-bookings/halls */
    let halls = [];

    const hallByName = name => halls.find(h => h.hallName.toLowerCase() === String(name || "").trim().toLowerCase());

    const VIEWS = {
        dashboard:    { title: "Dashboard",           sub: "Booking totals and the next events on the calendar." },
        bookings:     { title: "All Bookings",        sub: "Search by ID, edit details or cancel a booking." },
        booking:      { title: "New Booking",         sub: "Enter the event details. The system blocks a hall that is already taken on that date." },
        availability: { title: "Availability",        sub: "See whether a hall is free on a given date before you promise it." },
        reports:      { title: "Reports",            sub: "Narrow the bookings by date range, capacity or status." },
        api:          { title: "API Guide",          sub: "Every REST endpoint of this project. Click a method button to try it live." }
    };

    /* ------------------------------------------------------------
       Helpers
       ------------------------------------------------------------ */
    function escapeHtml(value) {
        return String(value ?? "").replace(/[&<>"']/g, ch => ({
            "&": "&amp;", "<": "&lt;", ">": "&gt;", '"': "&quot;", "'": "&#39;"
        }[ch]));
    }

    function formatDate(iso) {
        if (!iso) return "";
        const [y, m, d] = iso.split("-").map(Number);
        return new Date(y, m - 1, d).toLocaleDateString("en-IN", { day: "2-digit", month: "short", year: "numeric" });
    }

    function todayPlusDays(days) {
        const d = new Date();
        d.setDate(d.getDate() + days);
        const mm = String(d.getMonth() + 1).padStart(2, "0");
        const dd = String(d.getDate()).padStart(2, "0");
        return `${d.getFullYear()}-${mm}-${dd}`;
    }

    class ApiError extends Error {
        constructor(status, body) {
            super((body && body.message) || `Request failed (HTTP ${status}).`);
            this.status = status;
            this.fieldErrors = (body && body.errors) || {};
        }
    }

    /** Calls the backend. Returns parsed JSON, or null for HTTP 204 No Content. */
    async function request(path = "", options = {}) {
        const response = await fetch(API + path, {
            headers: { "Accept": "application/json", "Content-Type": "application/json" },
            ...options
        });

        if (response.status === 204) {
            return null;
        }

        const text = await response.text();
        let body = null;
        if (text) {
            try { body = JSON.parse(text); } catch (e) { body = null; }
        }
        if (!response.ok) {
            throw new ApiError(response.status, body);
        }
        return body;
    }

    function errorText(err) {
        if (err instanceof ApiError) return err.message;
        return "Cannot reach the server. Check that the application is still running.";
    }

    function toast(message, type = "success") {
        const stack = $("#toastStack");
        const el = document.createElement("div");
        el.className = `toast align-items-center text-bg-${type} border-0`;
        el.setAttribute("role", type === "danger" ? "alert" : "status");
        el.innerHTML = `<div class="d-flex"><div class="toast-body">${escapeHtml(message)}</div>` +
            `<button type="button" class="btn-close btn-close-white me-2 m-auto" data-bs-dismiss="toast" aria-label="Close"></button></div>`;
        stack.appendChild(el);
        const instance = new bootstrap.Toast(el, { delay: type === "danger" ? 6000 : 3500 });
        el.addEventListener("hidden.bs.toast", () => el.remove());
        instance.show();
    }

    /** Bootstrap confirmation dialog. Resolves to true when the user confirms. */
    function confirmDialog({ title, message, okText, okClass }) {
        return new Promise(resolve => {
            const el = $("#confirmModal");
            const ok = $("#confirmOk");
            $("#confirmTitle").textContent = title;
            $("#confirmMessage").textContent = message;
            ok.textContent = okText;
            ok.className = `btn ${okClass}`;
            const modal = bootstrap.Modal.getOrCreateInstance(el);
            let confirmed = false;
            const onOk = () => { confirmed = true; modal.hide(); };
            const onHidden = () => {
                ok.removeEventListener("click", onOk);
                el.removeEventListener("hidden.bs.modal", onHidden);
                resolve(confirmed);
            };
            ok.addEventListener("click", onOk);
            el.addEventListener("hidden.bs.modal", onHidden);
            modal.show();
        });
    }

    function statusBadge(status) {
        const s = String(status || "").toUpperCase();
        const cls = s === "CONFIRMED" ? "bg-success"
                  : s === "PENDING"   ? "bg-warning text-dark"
                  : s === "CANCELLED" ? "bg-danger"
                  : "bg-secondary";
        return `<span class="badge ${cls}">${escapeHtml(s)}</span>`;
    }

    /* ------------------------------------------------------------
       Table rendering (used by the dashboard, all bookings and the reports)
       ------------------------------------------------------------ */
    function hallCell(name) {
        const h = hallByName(name);
        return h ? `${escapeHtml(h.hallName)}<small class="hall-no">${escapeHtml(h.hallNumber)}</small>` : escapeHtml(name);
    }

    function renderTable(container, bookings, withActions, emptyMessage) {
        if (!bookings || bookings.length === 0) {
            container.innerHTML = `<div class="empty-state">${escapeHtml(emptyMessage || "No bookings found.")}</div>`;
            return;
        }

        const rows = bookings.map(b => {
            const cancelled = String(b.bookingStatus).toUpperCase() === "CANCELLED";
            const actions = withActions ? `
                <td>
                    <div class="row-actions">
                        <button type="button" class="btn btn-sm btn-outline-primary" data-action="edit" data-id="${b.id}">Edit</button>
                        ${cancelled
                            ? `<button type="button" class="btn btn-sm btn-outline-secondary" data-action="delete" data-id="${b.id}">Delete</button>`
                            : `<button type="button" class="btn btn-sm btn-outline-danger" data-action="cancel" data-id="${b.id}">Cancel</button>`}
                    </div>
                </td>` : "";
            return `
                <tr>
                    <td>${b.id}</td>
                    <td>${escapeHtml(b.customerName)}</td>
                    <td>${hallCell(b.hallName)}</td>
                    <td>${escapeHtml(formatDate(b.eventDate))}</td>
                    <td class="num">${b.hallCapacity}</td>
                    <td class="num">${escapeHtml(money.format(b.rentAmount))}</td>
                    <td>${statusBadge(b.bookingStatus)}</td>
                    ${actions}
                </tr>`;
        }).join("");

        container.innerHTML = `
            <div class="table-responsive">
                <table class="table table-hover align-middle">
                    <thead>
                        <tr>
                            <th>ID</th><th>Customer name</th><th>Hall name</th><th>Event date</th>
                            <th class="num">Hall capacity</th><th class="num">Rent amount</th><th>Booking status</th>
                            ${withActions ? "<th>Actions</th>" : ""}
                        </tr>
                    </thead>
                    <tbody>${rows}</tbody>
                </table>
            </div>`;
    }

    /* ------------------------------------------------------------
       Navigation
       ------------------------------------------------------------ */
    let currentView = null;

    /** Shows one "page". The address bar hash (#bookings, #reports ...) is updated so the
        browser Back/Forward buttons and bookmarks work. */
    function showView(name, replace = false) {
        if (!VIEWS[name]) name = "dashboard";
        Object.keys(VIEWS).forEach(key => {
            $(`#view-${key}`).classList.toggle("d-none", key !== name);
        });
        $$(".rail-link").forEach(link => link.classList.toggle("active", link.dataset.view === name));
        $("#viewTitle").textContent = name === "booking" && $("#id").value ? "Edit Booking" : VIEWS[name].title;
        $("#viewSubtitle").textContent = VIEWS[name].sub;
        currentView = name;
        if (location.hash !== `#${name}`) {
            const url = `${location.pathname}${location.search}#${name}`;
            if (replace) history.replaceState(null, "", url); else history.pushState(null, "", url);
        }
        window.scrollTo(0, 0);
    }

    window.addEventListener("hashchange", () => {
        const name = location.hash.slice(1);
        if (VIEWS[name] && name !== currentView) showView(name, true);
    });

    /* ------------------------------------------------------------
       Overview: statistics + bookings table
       ------------------------------------------------------------ */
    async function loadSummary() {
        try {
            const s = await request("/reports/summary");
            $("#statTotal").textContent = s.totalBookings;
            $("#statConfirmed").textContent = s.confirmedBookings;
            $("#statPending").textContent = s.pendingBookings;
            $("#statCancelled").textContent = s.cancelledBookings;
            $("#statRevenue").textContent = money.format(s.confirmedRevenue);
        } catch (err) {
            toast(errorText(err), "danger");
        }
    }

    async function loadBookings() {
        const container = $("#bookingsTable");
        try {
            const bookings = await request();
            renderTable(container, bookings, true, "No bookings yet. Add the first one from New Booking.");
            const upcoming = bookings.filter(b => String(b.bookingStatus).toUpperCase() !== "CANCELLED"
                                                  && b.eventDate >= todayPlusDays(0)).slice(0, 5);
            renderTable($("#upcomingTable"), upcoming, false, "No upcoming events.");
        } catch (err) {
            container.innerHTML = `<div class="alert alert-danger mb-0">${escapeHtml(errorText(err))}</div>`;
        }
    }

    async function refreshAll() {
        await Promise.all([loadBookings(), loadSummary()]);
    }

    $("#idSearchForm").addEventListener("submit", async event => {
        event.preventDefault();
        const id = $("#searchId").value.trim();
        if (!id) return;
        try {
            const booking = await request(`/${encodeURIComponent(id)}`);
            renderTable($("#bookingsTable"), [booking], true);
        } catch (err) {
            if (err instanceof ApiError && err.status === 404) {
                $("#bookingsTable").innerHTML = `<div class="empty-state">No booking found with ID ${escapeHtml(id)}.</div>`;
            } else {
                toast(errorText(err), "danger");
            }
        }
    });

    $("#showAllBtn").addEventListener("click", () => {
        $("#searchId").value = "";
        loadBookings();
    });

    /* Edit / cancel / delete buttons (event delegation) */
    $("#bookingsTable").addEventListener("click", async event => {
        const btn = event.target.closest("button[data-action]");
        if (!btn) return;
        const id = btn.dataset.id;

        if (btn.dataset.action === "edit") {
            await startEdit(id);
        } else if (btn.dataset.action === "cancel") {
            if (!(await confirmDialog({
                title: "Cancel booking?",
                message: `Booking ${id} will be marked CANCELLED and the date becomes free for others.`,
                okText: "Cancel booking",
                okClass: "btn-danger"
            }))) return;
            try {
                await request(`/${id}`, { method: "DELETE" });
                toast(`Booking ${id} cancelled.`);
                await refreshAll();
            } catch (err) {
                toast(errorText(err), "danger");
            }
        } else if (btn.dataset.action === "delete") {
            if (!(await confirmDialog({
                title: "Delete booking?",
                message: `Booking ${id} will be removed permanently. This cannot be undone.`,
                okText: "Delete permanently",
                okClass: "btn-danger"
            }))) return;
            try {
                await request(`/${id}?permanent=true`, { method: "DELETE" });
                toast(`Booking ${id} deleted.`);
                await refreshAll();
            } catch (err) {
                toast(errorText(err), "danger");
            }
        }
    });

    /* ------------------------------------------------------------
       Booking form (create + edit)
       ------------------------------------------------------------ */
    const form = $("#bookingForm");
    const FIELDS = ["customerName", "hallName", "eventDate", "hallCapacity", "rentAmount", "bookingStatus"];

    function clearFormErrors() {
        $("#formAlert").classList.add("d-none");
        FIELDS.forEach(name => {
            const input = $(`#${name}`);
            input.classList.remove("is-invalid");
            const fb = $(`[data-error-for="${name}"]`);
            if (fb.dataset.default) fb.textContent = fb.dataset.default;
        });
    }

    function resetForm() {
        form.reset();
        $("#id").value = "";
        $("#bookingStatus").value = "PENDING";
        $("#formTitle").textContent = "New Booking";
        $("#editFlag").classList.add("d-none");
        $("#saveBtn").textContent = "Submit Booking";
        $("#navBooking .nav-text").textContent = "New Booking";
        clearFormErrors();
    }

    function showFieldError(name, message) {
        const input = $(`#${name}`);
        const fb = $(`[data-error-for="${name}"]`);
        if (!input || !fb) return;
        if (!fb.dataset.default) fb.dataset.default = fb.textContent;
        fb.textContent = message;
        input.classList.add("is-invalid");
    }

    function showFormError(message, fieldErrors) {
        const alert = $("#formAlert");
        alert.textContent = message;
        alert.classList.remove("d-none");
        Object.entries(fieldErrors || {}).forEach(([field, msg]) => showFieldError(field, msg));
    }

    async function startEdit(id) {
        try {
            const b = await request(`/${id}`);
            resetForm();
            $("#id").value = b.id;
            $("#customerName").value = b.customerName;
            ensureHallOption($("#hallName"), b.hallName);
            $("#hallName").value = hallByName(b.hallName) ? hallByName(b.hallName).hallName : b.hallName;
            $("#eventDate").value = b.eventDate;
            $("#hallCapacity").value = b.hallCapacity;
            $("#rentAmount").value = b.rentAmount;
            $("#bookingStatus").value = String(b.bookingStatus).toUpperCase();
            $("#formTitle").textContent = "Edit Booking";
            $("#editFlagId").textContent = `#${b.id}`;
            $("#editFlag").classList.remove("d-none");
            $("#saveBtn").textContent = "Update booking";
            $("#navBooking .nav-text").textContent = "Edit Booking";
            showView("booking");
            $("#customerName").focus();
        } catch (err) {
            toast(errorText(err), "danger");
        }
    }

    /* Customer name: numbers are not allowed (checked while typing) */
    (function () {
        const el = $("#customerName");
        const fb = $('[data-error-for="customerName"]');
        let timer = null;
        const NAME_MSG = "Numbers are not allowed in the customer name.";

        const warn = () => {
            if (!fb.dataset.default) fb.dataset.default = fb.textContent;
            fb.textContent = NAME_MSG;
            el.classList.add("is-invalid");
            clearTimeout(timer);
            timer = setTimeout(clear, 3000);
        };
        const clear = () => {
            if (fb.textContent !== NAME_MSG) return;
            el.classList.remove("is-invalid");
            fb.textContent = fb.dataset.default || fb.textContent;
        };

        // Digit key pressed (top row or numpad): blocked before it reaches the field
        el.addEventListener("keydown", e => {
            if (!e.ctrlKey && !e.metaKey && !e.altKey && /^\d$/.test(e.key)) { e.preventDefault(); warn(); }
        });
        // Digit typed by other means (mobile keyboards etc.): never enters the field
        el.addEventListener("beforeinput", e => {
            if (e.data && /\d/.test(e.data)) { e.preventDefault(); warn(); }
        });
        // Fallback for paste / autofill: strip digits and show the same error
        el.addEventListener("input", () => {
            if (/\d/.test(el.value)) {
                const pos = el.selectionStart - (el.value.slice(0, el.selectionStart).match(/\d/g) || []).length;
                el.value = el.value.replace(/\d/g, "");
                el.setSelectionRange(pos, pos);
                warn();
            } else {
                clear();
            }
        });
        el.addEventListener("blur", clear);
    })();

    function clientValidate() {
        let ok = true;
        const val = name => $(`#${name}`).value.trim();

        if (!val("customerName")) { showFieldError("customerName", "Customer name cannot be empty."); ok = false; }
        else if (/\d/.test(val("customerName"))) { showFieldError("customerName", "Customer name must not contain numbers."); ok = false; }
        if (!val("hallName")) { showFieldError("hallName", "Please select a hall."); ok = false; }
        if (!val("eventDate")) {
            showFieldError("eventDate", "Event date is required."); ok = false;
        } else if (val("eventDate") < todayPlusDays(1)) {
            showFieldError("eventDate", "Event date must be in the future."); ok = false;
        }
        if (!val("hallCapacity") || Number(val("hallCapacity")) <= 50) {
            showFieldError("hallCapacity", "Hall capacity must be greater than 50."); ok = false;
        }
        if (!val("rentAmount") || Number(val("rentAmount")) <= 0) {
            showFieldError("rentAmount", "Rent amount must be greater than zero."); ok = false;
        }
        return ok;
    }

    form.addEventListener("submit", async event => {
        event.preventDefault();
        clearFormErrors();
        if (!clientValidate()) {
            showFormError("Please correct the highlighted fields.");
            return;
        }

        const id = $("#id").value;
        const payload = {
            customerName: $("#customerName").value.trim(),
            hallName: $("#hallName").value.trim(),
            eventDate: $("#eventDate").value,
            hallCapacity: parseInt($("#hallCapacity").value, 10),
            rentAmount: Number($("#rentAmount").value),
            bookingStatus: $("#bookingStatus").value
        };

        const saveBtn = $("#saveBtn");
        saveBtn.disabled = true;
        try {
            if (id) {
                await request(`/${id}`, { method: "PUT", body: JSON.stringify(payload) });
                toast(`Booking ${id} updated.`);
            } else {
                const created = await request("", { method: "POST", body: JSON.stringify(payload) });
                toast(`Booking ${created.id} saved.`);
            }
            resetForm();
            await refreshAll();
            showView("bookings");
        } catch (err) {
            showFormError(errorText(err), err.fieldErrors);
        } finally {
            saveBtn.disabled = false;
        }
    });

    $("#resetBtn").addEventListener("click", resetForm);


    /* ------------------------------------------------------------
       Halls (mantaps): drop-downs and auto-fill
       ------------------------------------------------------------ */
    function fillHallSelect(select) {
        const keep = select.value;
        select.innerHTML = `<option value="">Select a hall (mantap)</option>` +
            halls.map(h => `<option value="${escapeHtml(h.hallName)}">${escapeHtml(h.hallNumber)} \u00B7 ${escapeHtml(h.hallName)} (${h.hallCapacity} guests)</option>`).join("");
        if (keep) select.value = keep;
    }

    /** Edit mode: a booking saved with a name that is not in the catalogue still shows up. */
    function ensureHallOption(select, name) {
        if (name && !hallByName(name) && !Array.from(select.options).some(o => o.value === name)) {
            select.insertAdjacentHTML("beforeend", `<option value="${escapeHtml(name)}">${escapeHtml(name)}</option>`);
        }
    }

    $("#hallName").addEventListener("change", () => {
        const h = hallByName($("#hallName").value);
        if (h) {
            $("#hallCapacity").value = h.hallCapacity;
            $("#rentAmount").value = h.rentAmount;
        } else {
            $("#hallCapacity").value = "";
        }
    });

    async function loadHalls() {
        try {
            halls = await request("/halls");
            fillHallSelect($("#hallName"));
            fillHallSelect($("#availHall"));
        } catch (err) {
            toast(errorText(err), "danger");
        }
    }

    /* ------------------------------------------------------------
       API guide: every endpoint, with a live "try it" dialog
       ------------------------------------------------------------ */
    const sampleBody = () => {
        const h = halls[0] || { hallName: "Royal Palace Hall", hallCapacity: 400, rentAmount: 85000 };
        return JSON.stringify({
            customerName: "Ananya Shetty",
            hallName: h.hallName,
            eventDate: todayPlusDays(120),
            hallCapacity: h.hallCapacity,
            rentAmount: h.rentAmount,
            bookingStatus: "PENDING"
        }, null, 2);
    };

    const ENDPOINTS = [
        { op: "BookingAdd",     method: "POST",   path: "",                   input: "Body: HallBookingDTO",   output: "HallBookingDTO",       status: 201, body: true },
        { op: "BookingDisplay", method: "GET",    path: "",                   input: "None",                   output: "List<HallBookingDTO>", status: 200 },
        { op: "BookingGetById", method: "GET",    path: "/{id}",              input: "Path: id",               output: "HallBookingDTO",       status: 200, fields: [{ name: "id", in: "path", value: "1" }] },
        { op: "BookingUpdate",  method: "PUT",    path: "/{id}",              input: "Path: id, Body: DTO",    output: "HallBookingDTO",       status: 200, body: true, fields: [{ name: "id", in: "path", value: "1" }] },
        { op: "BookingCancel",  method: "DELETE", path: "/{id}",              input: "Path: id",               output: "Void",                 status: 204, fields: [{ name: "id", in: "path", value: "1" }, { name: "permanent", in: "query", value: "false", options: ["false", "true"], hint: "false = mark CANCELLED, true = remove the row" }] },
        { op: "Rep: Dates",     method: "GET",    path: "/reports/dates",     input: "Query: start, end",      output: "List<HallBookingDTO>", status: 200, fields: [{ name: "start", in: "query", type: "date", value: () => todayPlusDays(1) }, { name: "end", in: "query", type: "date", value: () => todayPlusDays(365) }] },
        { op: "Rep: Capacity",  method: "GET",    path: "/reports/capacity",  input: "Query: minCapacity",     output: "List<HallBookingDTO>", status: 200, fields: [{ name: "minCapacity", in: "query", type: "number", value: "300" }] },
        { op: "Rep: Status",    method: "GET",    path: "/reports/status",    input: "Query: status",          output: "List<HallBookingDTO>", status: 200, fields: [{ name: "status", in: "query", value: "CONFIRMED", options: ["CONFIRMED", "PENDING", "CANCELLED"] }] },
        { op: "Availability",   method: "GET",    path: "/availability",      input: "Query: hallName, eventDate", output: "Availability JSON", status: 200, extra: true, fields: [{ name: "hallName", in: "query", value: () => (halls[0] ? halls[0].hallName : "Royal Palace Hall") }, { name: "eventDate", in: "query", type: "date", value: () => todayPlusDays(30) }] },
        { op: "Rep: Summary",   method: "GET",    path: "/reports/summary",   input: "None",                   output: "Statistics JSON",      status: 200, extra: true },
        { op: "Halls",          method: "GET",    path: "/halls",             input: "None",                   output: "List<HallInfoDTO>",    status: 200, extra: true }
    ];

    const valueOf = v => (typeof v === "function" ? v() : v);

    function renderApiGuide() {
        $("#apiRows").innerHTML = ENDPOINTS.map((e, i) => `
            <tr>
                <td class="fw-semibold">${escapeHtml(e.op)}${e.extra ? ' <span class="badge text-bg-light border">extra</span>' : ""}</td>
                <td><button type="button" class="m-badge m-${e.method.toLowerCase()}" data-try="${i}">${e.method}</button></td>
                <td><code class="api-path">${escapeHtml(API + e.path)}</code></td>
                <td class="text-muted">${escapeHtml(e.input)}</td>
                <td class="text-muted">${escapeHtml(e.output)}</td>
                <td class="num fw-semibold">${e.status}</td>
            </tr>`).join("");
    }

    let tryEndpoint = null;

    function openTry(index) {
        const e = ENDPOINTS[index];
        tryEndpoint = e;
        const badge = $("#tryMethod");
        badge.textContent = e.method;
        badge.className = `m-badge m-${e.method.toLowerCase()}`;
        $("#tryTitle").textContent = e.op;
        $("#tryUrl").textContent = API + e.path;

        $("#tryFields").innerHTML = (e.fields || []).map((f, i) => {
            const val = escapeHtml(valueOf(f.value));
            const control = f.options
                ? `<select class="form-select" id="try_${i}">${f.options.map(o => `<option${o === valueOf(f.value) ? " selected" : ""}>${o}</option>`).join("")}</select>`
                : `<input class="form-control" id="try_${i}" type="${f.type || "text"}" value="${val}">`;
            return `<div class="col-md-6"><label class="form-label" for="try_${i}">${escapeHtml(f.name)} <span class="text-muted fw-normal">(${f.in})</span></label>${control}${f.hint ? `<div class="form-text">${escapeHtml(f.hint)}</div>` : ""}</div>`;
        }).join("");

        $("#tryBodyWrap").classList.toggle("d-none", !e.body);
        if (e.body) $("#tryBody").value = sampleBody();
        $("#tryResult").classList.add("d-none");
        bootstrap.Modal.getOrCreateInstance($("#tryModal")).show();
    }

    async function sendTry() {
        const e = tryEndpoint;
        if (!e) return;
        let path = e.path;
        const query = new URLSearchParams();
        (e.fields || []).forEach((f, i) => {
            const v = $(`#try_${i}`).value.trim();
            if (f.in === "path") path = path.replace(`{${f.name}}`, encodeURIComponent(v));
            else if (v !== "") query.set(f.name, v);
        });
        const qs = query.toString();
        const url = API + path + (qs ? `?${qs}` : "");
        const options = { method: e.method, headers: { "Accept": "application/json" } };
        if (e.body) {
            options.headers["Content-Type"] = "application/json";
            options.body = $("#tryBody").value;
        }

        const btn = $("#trySend");
        btn.disabled = true;
        const started = performance.now();
        let statusText, ok, output;
        try {
            const response = await fetch(url, options);
            const text = await response.text();
            ok = response.ok;
            statusText = `${response.status} ${response.statusText || ""}`.trim();
            if (!text) {
                output = response.status === 204 ? "(empty body: 204 No Content)" : "(empty body)";
            } else {
                try { output = JSON.stringify(JSON.parse(text), null, 2); } catch (x) { output = text; }
            }
            if (ok && e.method !== "GET") await refreshAll();
        } catch (err) {
            ok = false;
            statusText = "Network error";
            output = "Cannot reach the server. Check that the application is running.";
        } finally {
            btn.disabled = false;
        }
        $("#tryStatus").textContent = statusText;
        $("#tryStatus").className = `badge ${ok ? "bg-success" : "bg-danger"}`;
        $("#tryTime").textContent = `${Math.round(performance.now() - started)} ms`;
        $("#tryOutput").textContent = output;
        $("#tryResult").classList.remove("d-none");
    }

    $("#apiRows").addEventListener("click", event => {
        const btn = event.target.closest("[data-try]");
        if (btn) openTry(Number(btn.dataset.try));
    });
    $("#trySend").addEventListener("click", sendTry);
    renderApiGuide();

    /* ------------------------------------------------------------
       Availability checker
       ------------------------------------------------------------ */
    $("#availabilityForm").addEventListener("submit", async event => {
        event.preventDefault();
        const hall = $("#availHall").value.trim();
        const date = $("#availDate").value;
        const out = $("#availabilityResult");

        if (!hall || !date) {
            out.innerHTML = `<div class="alert alert-warning mb-0">Enter a hall name and pick an event date.</div>`;
            return;
        }

        try {
            const params = new URLSearchParams({ hallName: hall, eventDate: date });
            const result = await request(`/availability?${params.toString()}`);
            const available = result.available === true;
            out.innerHTML = `
                <div class="avail-result ${available ? "ok" : "booked"}">
                    <h3>${available ? "Available" : "Already booked"}</h3>
                    <p class="mb-0">${escapeHtml(result.hallName)} on ${escapeHtml(formatDate(result.eventDate))}: ${escapeHtml(result.message)}</p>
                </div>`;
        } catch (err) {
            out.innerHTML = `<div class="alert alert-danger mb-0">${escapeHtml(errorText(err))}</div>`;
        }
    });

    /* ------------------------------------------------------------
       Reports and filters
       ------------------------------------------------------------ */
    async function runReport(path, title, emptyMessage) {
        const panel = $("#reportPanel");
        const table = $("#reportTable");
        try {
            const results = await request(path);
            $("#reportTitle").textContent = `${title} (${results.length} found)`;
            renderTable(table, results, false, emptyMessage);
            panel.classList.remove("d-none");
        } catch (err) {
            toast(errorText(err), "danger");
        }
    }

    $("#dateReportForm").addEventListener("submit", event => {
        event.preventDefault();
        const start = $("#dateFrom").value;
        const end = $("#dateTo").value;
        if (!start || !end) { toast("Pick both a From and a To date.", "warning"); return; }
        if (end < start) { toast("The To date cannot be before the From date.", "warning"); return; }
        const params = new URLSearchParams({ start, end });
        runReport(`/reports/dates?${params}`,
                  `Events from ${formatDate(start)} to ${formatDate(end)}`,
                  "No bookings fall in that date range.");
    });

    $("#capacityReportForm").addEventListener("submit", event => {
        event.preventDefault();
        const min = $("#minCapacity").value;
        if (min === "" || Number(min) < 0) { toast("Enter a minimum capacity of zero or more.", "warning"); return; }
        runReport(`/reports/capacity?${new URLSearchParams({ minCapacity: min })}`,
                  `Halls seating at least ${min} guests`,
                  "No bookings match that capacity.");
    });

    $("#statusReportForm").addEventListener("submit", event => {
        event.preventDefault();
        const status = $("#statusFilter").value;
        runReport(`/reports/status?${new URLSearchParams({ status })}`,
                  `${status} bookings`,
                  `No ${status} bookings found.`);
    });

    $("#clearReportBtn").addEventListener("click", () => {
        $("#reportPanel").classList.add("d-none");
        $("#reportTable").innerHTML = "";
    });

    /* ------------------------------------------------------------
       Start-up
       ------------------------------------------------------------ */
    /* Every element with data-view (sidebar links, quick-action cards, "view all") opens that page */
    $$("[data-view]").forEach(el => el.addEventListener("click", event => {
        event.preventDefault();
        const name = el.dataset.view;
        showView(name);
        if (name === "booking" && !$("#id").value) {
            $("#customerName").focus();
        }
    }));

    $("#todayChip").textContent = new Date().toLocaleDateString("en-IN", {
        weekday: "short", day: "2-digit", month: "short", year: "numeric"
    });

    $("#eventDate").min = todayPlusDays(1);
    $("#availDate").min = "";   // availability can be checked for any date
    showView(VIEWS[location.hash.slice(1)] ? location.hash.slice(1) : "dashboard", true);
    loadHalls().then(refreshAll);
})();
