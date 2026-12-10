const form = document.querySelector("#query-form");
const questionInput = document.querySelector("#question");
const submitButton = document.querySelector("#submit-button");
const buttonLabel = document.querySelector("#button-label");
const errorPanel = document.querySelector("#error-panel");
const resultPanel = document.querySelector("#result-panel");
const schemaList = document.querySelector("#schema-list");
const loginScreen = document.querySelector("#login-screen");
const appShell = document.querySelector("#app-shell");
const loginForm = document.querySelector("#login-form");
const loginError = document.querySelector("#login-error");
const demoSessionKey = "querycraft-demo-session";
const pageNames = {
    query: "Ask your data",
    schema: "Data schema",
    health: "System health",
};
let schemaData = [];

document.querySelectorAll(".nav-item[data-page]").forEach((button) => {
    button.addEventListener("click", () => {
        const page = button.dataset.page;
        const path = page === "query" ? "/" : `/${page}`;
        window.history.pushState(null, "", path);
        showCurrentPage();
    });
});

document.querySelector("#refresh-schema").addEventListener("click", loadSchema);
document.querySelector("#schema-search").addEventListener("input", renderSchemaCatalog);
document.querySelector("#refresh-health").addEventListener("click", loadHealth);
window.addEventListener("popstate", showCurrentPage);
window.addEventListener("hashchange", showCurrentPage);

loginForm.addEventListener("submit", (event) => {
    event.preventDefault();
    const email = document.querySelector("#login-email").value.trim().toLowerCase();
    const password = document.querySelector("#login-password").value;
    if (email !== "demo@querycraft.local" || password !== "demo1234") {
        loginError.textContent = "Those demo credentials don't match. Please try again.";
        loginError.classList.remove("hidden");
        return;
    }

    sessionStorage.setItem(demoSessionKey, "signed-in");
    showWorkspace();
});

document.querySelector("#logout-button").addEventListener("click", () => {
    sessionStorage.removeItem(demoSessionKey);
    appShell.classList.add("hidden");
    loginScreen.classList.remove("hidden");
    loginError.classList.add("hidden");
});

document.querySelectorAll(".example-chip").forEach((chip) => {
    chip.addEventListener("click", () => {
        questionInput.value = chip.dataset.question;
        questionInput.focus();
    });
});

form.addEventListener("submit", async (event) => {
    event.preventDefault();
    const question = questionInput.value.trim();
    if (!question) {
        questionInput.focus();
        return;
    }

    setLoading(true);
    errorPanel.classList.add("hidden");
    resultPanel.classList.add("hidden");
    try {
        const response = await fetch("/api/query", {
            method: "POST",
            headers: {
                "Content-Type": "application/json",
                "X-CSRFToken": form.querySelector("[name=csrfmiddlewaretoken]").value,
            },
            body: JSON.stringify({ question }),
        });
        const payload = await response.json();
        if (!response.ok) {
            throw new Error(payload.message || "The query could not be completed.");
        }
        renderResult(payload);
    } catch (error) {
        errorPanel.textContent = error.message || "Unable to reach the application.";
        errorPanel.classList.remove("hidden");
    } finally {
        setLoading(false);
    }
});

function setLoading(loading) {
    submitButton.disabled = loading;
    buttonLabel.textContent = loading ? "Generating & running…" : "Generate & run";
}

function renderResult(result) {
    document.querySelector("#result-title").textContent = result.question;
    document.querySelector("#row-count").textContent =
        `${result.rowCount} ${result.rowCount === 1 ? "row" : "rows"} · ${result.model}`;
    document.querySelector("#sql-output").textContent = result.sql;

    const head = document.querySelector("#table-head");
    const body = document.querySelector("#table-body");
    head.replaceChildren();
    body.replaceChildren();
    const headerRow = document.createElement("tr");
    result.columns.forEach((column) => {
        const th = document.createElement("th");
        th.textContent = column;
        headerRow.append(th);
    });
    head.append(headerRow);

    result.rows.forEach((row) => {
        const tr = document.createElement("tr");
        result.columns.forEach((column) => {
            const td = document.createElement("td");
            const value = row[column];
            td.textContent = value == null ? "—" : formatValue(value);
            tr.append(td);
        });
        body.append(tr);
    });

    document.querySelector("#empty-results").classList.toggle("hidden", result.rows.length !== 0);
    document.querySelector("#truncated-note").classList.toggle("hidden", !result.truncated);
    renderChart(result.columns, result.rows);
    resultPanel.classList.remove("hidden");
    resultPanel.scrollIntoView({ behavior: "smooth", block: "start" });
}

function formatValue(value) {
    if (typeof value === "number") {
        return new Intl.NumberFormat(undefined, { maximumFractionDigits: 2 }).format(value);
    }
    return String(value);
}

function renderChart(columns, rows) {
    const container = document.querySelector("#chart-container");
    container.replaceChildren();
    const numericColumn = columns.find((column) =>
        rows.some((row) => typeof row[column] === "number"));
    if (!numericColumn || rows.length < 2) {
        container.classList.add("hidden");
        return;
    }

    const labelColumn = columns.find((column) => column !== numericColumn);
    const values = rows.map((row) => Number(row[numericColumn]));
    const min = Math.min(0, ...values);
    const max = Math.max(...values);
    const range = max - min || 1;
    const width = 720;
    const height = 145;
    const points = values.map((value, index) => {
        const x = 25 + index * (width - 50) / (values.length - 1);
        const y = height - 23 - ((value - min) / range) * (height - 45);
        return { x, y };
    });

    const svg = document.createElementNS("http://www.w3.org/2000/svg", "svg");
    svg.setAttribute("viewBox", `0 0 ${width} ${height}`);
    for (let grid = 0; grid < 3; grid += 1) {
        const y = 18 + grid * 48;
        const line = document.createElementNS(svg.namespaceURI, "line");
        line.setAttribute("x1", "20");
        line.setAttribute("x2", String(width - 20));
        line.setAttribute("y1", String(y));
        line.setAttribute("y2", String(y));
        line.setAttribute("class", "chart-grid");
        svg.append(line);
    }
    const path = document.createElementNS(svg.namespaceURI, "polyline");
    path.setAttribute("points", points.map((point) => `${point.x},${point.y}`).join(" "));
    path.setAttribute("class", "chart-line");
    svg.append(path);

    points.forEach((point, index) => {
        const dot = document.createElementNS(svg.namespaceURI, "circle");
        dot.setAttribute("cx", String(point.x));
        dot.setAttribute("cy", String(point.y));
        dot.setAttribute("r", "4");
        dot.setAttribute("class", "chart-dot");
        svg.append(dot);

        const label = document.createElementNS(svg.namespaceURI, "text");
        label.setAttribute("x", String(point.x));
        label.setAttribute("y", String(height - 2));
        label.setAttribute("text-anchor", "middle");
        label.setAttribute("class", "chart-label");
        const text = String(rows[index][labelColumn] ?? index + 1);
        label.textContent = text.length > 12 ? `${text.slice(0, 10)}…` : text;
        svg.append(label);
    });
    container.append(svg);
    container.classList.remove("hidden");
}

async function loadSchema() {
    const schemaError = document.querySelector("#schema-error");
    const catalog = document.querySelector("#schema-catalog");
    schemaError.classList.add("hidden");
    catalog.innerHTML = '<div class="loading-card">Loading database schema…</div>';
    try {
        const response = await fetch("/api/schema");
        if (!response.ok) {
            throw new Error(`Schema request failed (${response.status}).`);
        }
        const tables = await response.json();
        if (!Array.isArray(tables)) {
            throw new Error("The schema endpoint returned an unexpected response.");
        }
        schemaData = tables;
        schemaList.replaceChildren();
        tables.forEach((table) => {
            const tableName = document.createElement("p");
            tableName.className = "schema-table";
            tableName.textContent = `▦  ${table.name.toLowerCase()}`;
            schemaList.append(tableName);
            table.columns.forEach((column) => {
                const item = document.createElement("p");
                item.className = "schema-column";
                item.textContent = column.name.toLowerCase();
                schemaList.append(item);
            });
        });
        document.querySelector("#schema-table-count").textContent = String(tables.length);
        document.querySelector("#schema-column-count").textContent =
            String(tables.reduce((count, table) => count + table.columns.length, 0));
        document.querySelector("#schema-relation-count").textContent =
            String(tables.reduce((count, table) => count + table.foreignKeys.length, 0));
        renderSchemaCatalog();
        renderRelationships();
    } catch (error) {
        schemaList.textContent = "Schema unavailable";
        catalog.replaceChildren();
        schemaError.textContent = error.message || "Unable to load database schema.";
        schemaError.classList.remove("hidden");
    }
}

if (sessionStorage.getItem(demoSessionKey) === "signed-in") {
    showWorkspace();
}

function showWorkspace() {
    loginScreen.classList.add("hidden");
    appShell.classList.remove("hidden");
    loadSchema();
    showCurrentPage();
}

function showCurrentPage() {
    if (sessionStorage.getItem(demoSessionKey) !== "signed-in") {
        return;
    }

    const pathPage = window.location.pathname.split("/").filter(Boolean).at(-1);
    const requestedPage = window.location.hash.slice(1) || pathPage || "query";
    const currentPage = Object.hasOwn(pageNames, requestedPage) ? requestedPage : "query";
    if (requestedPage !== currentPage) {
        const path = currentPage === "query" ? "/" : `/${currentPage}`;
        window.history.replaceState(null, "", path);
    }

    document.querySelectorAll(".workspace-page").forEach((page) => {
        page.classList.toggle("hidden", page.id !== `${currentPage}-page`);
    });
    document.querySelectorAll(".nav-item[data-page]").forEach((button) => {
        const active = button.dataset.page === currentPage;
        button.classList.toggle("active", active);
        button.setAttribute("aria-current", active ? "page" : "false");
    });
    document.querySelector("#page-breadcrumb").textContent = pageNames[currentPage];

    if (currentPage === "schema") {
        loadSchema();
    } else if (currentPage === "health") {
        loadHealth();
    }
}

function renderSchemaCatalog() {
    const catalog = document.querySelector("#schema-catalog");
    const query = document.querySelector("#schema-search").value.trim().toLowerCase();
    const tables = schemaData.filter((table) =>
        table.name.toLowerCase().includes(query)
        || table.columns.some((column) =>
            `${column.name} ${column.type}`.toLowerCase().includes(query)));

    catalog.replaceChildren();
    if (tables.length === 0) {
        const empty = document.createElement("div");
        empty.className = "empty-catalog";
        empty.textContent = schemaData.length === 0
            ? "No database tables were found."
            : "No tables or columns match your search.";
        catalog.append(empty);
        return;
    }

    tables.forEach((table) => {
        const card = document.createElement("article");
        card.className = "table-card";
        const heading = document.createElement("div");
        heading.className = "table-card-heading";
        const icon = document.createElement("span");
        icon.className = "table-icon";
        icon.textContent = "▦";
        const title = document.createElement("div");
        const name = document.createElement("h3");
        name.textContent = table.name;
        const count = document.createElement("span");
        count.textContent = `${table.columns.length} ${table.columns.length === 1 ? "column" : "columns"}`;
        title.append(name, count);
        heading.append(icon, title);

        const columnList = document.createElement("div");
        columnList.className = "column-list";
        table.columns.forEach((column) => {
            const row = document.createElement("div");
            row.className = "column-row";
            const columnName = document.createElement("span");
            columnName.className = "column-name";
            columnName.textContent = column.name;
            const badges = document.createElement("span");
            badges.className = "column-badges";
            if (column.primaryKey) {
                badges.append(createBadge("PRIMARY KEY", "key-badge"));
            }
            if (!column.nullable) {
                badges.append(createBadge("REQUIRED", "required-badge"));
            }
            const type = document.createElement("span");
            type.className = "column-type";
            type.textContent = column.type;
            row.append(columnName, badges, type);
            columnList.append(row);
        });
        card.append(heading, columnList);
        catalog.append(card);
    });
}

function createBadge(text, className) {
    const badge = document.createElement("span");
    badge.className = `column-badge ${className}`;
    badge.textContent = text;
    return badge;
}

function renderRelationships() {
    const panel = document.querySelector("#relationships-panel");
    const list = document.querySelector("#relationships-list");
    const relationships = schemaData.flatMap((table) => table.foreignKeys.map((key) => ({
        table: table.name,
        ...key,
    })));
    list.replaceChildren();
    panel.classList.toggle("hidden", relationships.length === 0);
    relationships.forEach((relationship) => {
        const item = document.createElement("div");
        item.className = "relationship-card";
        const source = document.createElement("span");
        source.textContent = `${relationship.table}.${relationship.column}`;
        const arrow = document.createElement("span");
        arrow.className = "relationship-arrow";
        arrow.textContent = "→";
        const target = document.createElement("span");
        target.textContent = `${relationship.referencedTable}.${relationship.referencedColumn}`;
        item.append(source, arrow, target);
        list.append(item);
    });
}

async function loadHealth() {
    setHealthState("health-app", "Checking…", "Checking application endpoint", "loading");
    setHealthState("health-db", "Checking…", "Checking database connection", "loading");
    setHealthState("health-groq", "Checking…", "Checking API-key configuration", "loading");
    setHealthOverall("loading", "Checking services…", "Connecting to application health checks");

    try {
        const response = await fetch("/api/health");
        if (!response.ok) {
            throw new Error(`Health request failed (${response.status}).`);
        }
        const health = await response.json();
        if (health.status !== "ok") {
            throw new Error("The application reported an unhealthy status.");
        }

        setHealthState("health-app", "Operational", "Health endpoint responded successfully", "good");
        const databaseReady = health.database === "connected";
        setHealthState(
            "health-db",
            databaseReady ? "Connected" : "Unavailable",
            databaseReady ? "Database connection check passed" : "Database connection check failed",
            databaseReady ? "good" : "bad");

        const groqReady = health.groqConfigured === true;
        setHealthState(
            "health-groq",
            groqReady ? "Configured" : "Demo mode",
            groqReady ? "API key is set; account access is not tested" : "Sample questions work locally; set GROQ_API_KEY for natural-language Groq queries",
            groqReady ? "good" : "warning");
        document.querySelector("#health-model").textContent = health.model || "Not configured";
        document.querySelector("#health-checked-at").textContent =
            new Intl.DateTimeFormat(undefined, { dateStyle: "medium", timeStyle: "short" }).format(new Date());

        if (!databaseReady) {
            setHealthOverall("bad", "Database unavailable", "The application is running, but the database check failed");
        } else if (!groqReady) {
            setHealthOverall("warning", "Demo mode ready", "Application and sample data are available; configure Groq for custom questions");
        } else {
            setHealthOverall("good", "All systems operational", "Application, database, and Groq configuration are ready");
        }
    } catch (error) {
        setHealthState("health-app", "Unavailable", error.message || "Health check could not complete", "bad");
        setHealthState("health-db", "Not checked", "Health endpoint must respond first", "warning");
        setHealthState("health-groq", "Not checked", "Health endpoint must respond first", "warning");
        setHealthOverall("bad", "Health check failed", error.message || "Unable to reach the application");
        document.querySelector("#health-model").textContent = "—";
        document.querySelector("#health-checked-at").textContent =
            new Intl.DateTimeFormat(undefined, { dateStyle: "medium", timeStyle: "short" }).format(new Date());
    }
}

function setHealthState(prefix, title, detail, state) {
    document.querySelector(`#${prefix}-status`).textContent = title;
    document.querySelector(`#${prefix}-detail`).textContent = detail;
    const indicator = document.querySelector(`#${prefix}-indicator`);
    indicator.className = `health-indicator ${state}`;
}

function setHealthOverall(state, title, detail) {
    const container = document.querySelector("#health-overall");
    container.className = `health-overall ${state}`;
    container.querySelector(".health-indicator").className = `health-indicator ${state}`;
    document.querySelector("#health-overall-title").textContent = title;
    document.querySelector("#health-overall-detail").textContent = detail;
}