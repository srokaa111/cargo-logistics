import { useEffect, useState } from "react";
import {
  AlertTriangle,
  ArrowDownRight,
  ArrowUpRight,
  Boxes,
  CircleDollarSign,
  Clock3,
  PackageCheck,
  Plane,
  RefreshCw,
  Search,
  Send,
  ShieldCheck,
} from "lucide-react";

const API = import.meta.env.VITE_API_URL || "http://localhost:8080/api";
const emptyForm = { label: "", source: "", destination: "", weight: "", category: "", dangerous: false };

async function apiRequest(path, options = {}) {
  const response = await fetch(`${API}${path}`, options);
  const body = await response.text();
  if (!response.ok) throw new Error(body || `Request failed (${response.status})`);
  try {
    return JSON.parse(body);
  } catch {
    return body;
  }
}

function formatWeight(value) {
  return `${Number(value).toLocaleString(undefined, { maximumFractionDigits: 1 })} kg`;
}

function StatusTag({ status }) {
  return <span className={`status-tag ${status === "Loading" ? "is-loading" : "is-transit"}`}><i />{status}</span>;
}

export default function App() {
  const [airports, setAirports] = useState([]);
  const [flights, setFlights] = useState([]);
  const [packages, setPackages] = useState([]);
  const [form, setForm] = useState(emptyForm);
  const [filters, setFilters] = useState({ id: "", status: "", minWeight: "" });
  const [notice, setNotice] = useState(null);
  const [loading, setLoading] = useState(true);
  const [working, setWorking] = useState(false);
  const [error, setError] = useState("");

  async function loadDashboard() {
    const data = await apiRequest("/data/all");
    setAirports(data.airports_and_zones || []);
    setFlights(data.active_flights || []);
    setPackages(data.packages || []);
  }

  useEffect(() => {
    loadDashboard()
      .catch((loadError) => setError(loadError.message))
      .finally(() => setLoading(false));
  }, []);

  function updateForm(event) {
    const { name, value, checked, type } = event.target;
    setForm((current) => ({ ...current, [name]: type === "checkbox" ? checked : value }));
  }

  function updateFilter(event) {
    const { name, value } = event.target;
    setFilters((current) => ({ ...current, [name]: value }));
  }

  async function registerPackage(event) {
    event.preventDefault();
    setWorking(true);
    setNotice(null);
    try {
      const message = await apiRequest("/packages/register", {
        method: "POST",
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify({ cargoData: { ...form, weight: Number(form.weight), dangerous: form.dangerous } }),
      });
      setNotice({ kind: "success", text: message });
      setForm(emptyForm);
      await loadDashboard();
    } catch (requestError) {
      setNotice({ kind: "error", text: requestError.message });
    } finally {
      setWorking(false);
    }
  }

  async function searchPackages(event) {
    event.preventDefault();
    const query = new URLSearchParams(Object.entries(filters).filter(([, value]) => value !== ""));
    try {
      setPackages(await apiRequest(`/packages/search?${query.toString()}`));
    } catch (requestError) {
      setNotice({ kind: "error", text: requestError.message });
    }
  }

  async function resetSearch() {
    setFilters({ id: "", status: "", minWeight: "" });
    try {
      setPackages(await apiRequest("/data/packages"));
    } catch (requestError) {
      setNotice({ kind: "error", text: requestError.message });
    }
  }

  async function departFlight(flightNumber) {
    setWorking(true);
    setNotice(null);
    try {
      const message = await apiRequest(`/flights/${encodeURIComponent(flightNumber)}/depart`, { method: "PATCH" });
      setNotice({ kind: "success", text: message });
      await loadDashboard();
    } catch (requestError) {
      setNotice({ kind: "error", text: requestError.message });
    } finally {
      setWorking(false);
    }
  }

  const loadingFlights = flights.filter((flight) => flight.status === "Loading").length;
  const totalCargo = flights.reduce((sum, flight) => sum + Number(flight.currentWeight), 0);
  const openCapacity = flights.reduce((sum, flight) => sum + Math.max(0, Number(flight.maxWeightCapacity) - Number(flight.currentWeight)), 0);

  if (loading) return <main className="boot-state"><span className="loader-mark"><Plane size={20} /></span><p>Connecting to cargo network</p></main>;

  return (
    <main className="app-shell">
      <header className="topbar">
        <a className="brand" href="#overview" aria-label="Wayline overview">
          <span className="brand-mark"><ArrowDownRight size={20} strokeWidth={2.5} /></span>
          <span>wayline<span className="brand-period">.</span></span>
        </a>
        <div className="topbar-meta"><span className="network-indicator" />NETWORK LIVE <span className="meta-divider" /> CARGO OPERATIONS</div>
        <button className="icon-button" type="button" title="Refresh dashboard" onClick={() => loadDashboard().catch((loadError) => setError(loadError.message))}>
          <RefreshCw size={17} />
        </button>
      </header>

      <section className="intro" id="overview">
        <div>
          <p className="eyebrow"><span>OPERATIONS</span><span className="eyebrow-rule" /> GLOBAL FREIGHT NETWORK</p>
          <h1>Move cargo.<br /><em>Keep it moving.</em></h1>
        </div>
        <div className="intro-note"><span className="note-index">01 / DISPATCH</span><p>Every route, every handoff,<br />in one place.</p></div>
      </section>

      {error && <div className="connection-error"><AlertTriangle size={17} />{error}<button onClick={() => { setError(""); loadDashboard().catch((e) => setError(e.message)); }}>Retry</button></div>}
      {notice && <div className={`notice ${notice.kind}`} role="status"><span>{notice.kind === "success" ? <ShieldCheck size={17} /> : <AlertTriangle size={17} />}</span><p>{notice.text}</p><button type="button" aria-label="Dismiss message" onClick={() => setNotice(null)}>×</button></div>}

      <section className="metric-strip" aria-label="Network summary">
        <div className="metric"><span className="metric-icon"><Plane size={17} /></span><div><span className="metric-label">Loading flights</span><strong>{loadingFlights.toString().padStart(2, "0")}</strong></div><span className="metric-foot">READY TO DEPART</span></div>
        <div className="metric"><span className="metric-icon orange"><Boxes size={17} /></span><div><span className="metric-label">Packages tracked</span><strong>{packages.length.toString().padStart(2, "0")}</strong></div><span className="metric-foot">CURRENT VIEW</span></div>
        <div className="metric"><span className="metric-icon pale"><CircleDollarSign size={17} /></span><div><span className="metric-label">Cargo in network</span><strong>{formatWeight(totalCargo)}</strong></div><span className="metric-foot">{formatWeight(openCapacity)} OPEN</span></div>
        <div className="metric-aside"><span>NETWORK STATUS</span><strong><i /> All systems operational</strong><small>Live inventory · {airports.length} airports</small></div>
      </section>

      <div className="workspace-grid">
        <aside className="control-rail">
          <section className="panel dispatch-panel">
            <div className="panel-heading"><div><span className="section-index">01</span><h2>Dispatch cargo</h2></div><span className="heading-icon"><Send size={16} /></span></div>
            <p className="panel-caption">Create a shipment and find its best available route.</p>
            <form className="dispatch-form" onSubmit={registerPackage}>
              <label>PACKAGE LABEL<input name="label" value={form.label} onChange={updateForm} placeholder="e.g. Studio equipment" required maxLength="200" /></label>
              <div className="field-row">
                <label>ORIGIN<select name="source" value={form.source} onChange={updateForm} required><option value="" disabled>Select airport</option>{airports.map((airport) => <option key={airport.code} value={airport.code}>{airport.code} · {airport.country}</option>)}</select></label>
                <label>DESTINATION<select name="destination" value={form.destination} onChange={updateForm} required><option value="" disabled>Select airport</option>{airports.map((airport) => <option key={airport.code} value={airport.code}>{airport.code} · {airport.country}</option>)}</select></label>
              </div>
              <div className="field-row">
                <label>WEIGHT <span className="field-unit">KG</span><input name="weight" type="number" value={form.weight} onChange={updateForm} placeholder="0.0" min="0.01" step="0.01" required /></label>
                <label>CARGO CATEGORY<input name="category" value={form.category} onChange={updateForm} placeholder="e.g. books" required maxLength="100" /></label>
              </div>
              <label className="danger-toggle"><input type="checkbox" name="dangerous" checked={form.dangerous} onChange={updateForm} /><span className="toggle-track"><i /></span><span>Dangerous goods <small>50% surcharge applies</small></span></label>
              <button className="dispatch-button" type="submit" disabled={working}><span>{working ? "Processing" : "Find route & dispatch"}</span><ArrowUpRight size={17} /></button>
            </form>
          </section>

          <section className="panel search-panel">
            <div className="panel-heading"><div><span className="section-index">02</span><h2>Track a shipment</h2></div><Search size={16} className="subtle-icon" /></div>
            <form className="search-form" onSubmit={searchPackages}>
              <label>TRACKING CODE<input name="id" value={filters.id} onChange={updateFilter} placeholder="TRK-0000" /></label>
              <div className="field-row">
                <label>STATUS<select name="status" value={filters.status} onChange={updateFilter}><option value="">All statuses</option><option>Loading</option><option>In transit</option></select></label>
                <label>MIN WEIGHT <span className="field-unit">KG</span><input name="minWeight" type="number" value={filters.minWeight} onChange={updateFilter} placeholder="Any" min="0" step="0.1" /></label>
              </div>
              <div className="search-actions"><button className="search-button" type="submit"><Search size={15} />Search records</button><button className="text-button" type="button" onClick={resetSearch}>Reset</button></div>
            </form>
          </section>
          <div className="rail-foot"><ShieldCheck size={15} /><span>ROUTES SCREENED AGAINST<br />AIRPORT CARGO RESTRICTIONS</span></div>
        </aside>

        <section className="operations-area">
          <section className="data-section flight-section">
            <div className="data-heading"><div><p className="eyebrow-small">NETWORK CONTROL <span> / {flights.length} FLIGHT PATHS</span></p><h2>Active flights</h2></div><span className="data-live"><i /> LIVE CAPACITY</span></div>
            <div className="table-scroll">
              <table className="data-table flight-table">
                <thead><tr><th>Flight</th><th>Route</th><th>Status</th><th>Load factor</th><th>Cost / kg</th><th /></tr></thead>
                <tbody>{flights.map((flight) => {
                  const percentage = Math.min(100, Math.round((Number(flight.currentWeight) / Number(flight.maxWeightCapacity)) * 100));
                  return <tr key={flight.flightNumber}>
                    <td className="flight-number">{flight.flightNumber}</td>
                    <td><span className="route-codes">{flight.departure}<span>→</span>{flight.arrival}</span></td>
                    <td><StatusTag status={flight.status} /></td>
                    <td><div className="load-cell"><div className="load-track"><i style={{ width: `${percentage}%` }} /></div><span>{formatWeight(flight.currentWeight)} <small>/ {formatWeight(flight.maxWeightCapacity)}</small></span></div></td>
                    <td className="fare">{Number(flight.pricePerKg).toFixed(2)}</td>
                    <td>{flight.status === "Loading" ? <button className="depart-button" type="button" disabled={working} onClick={() => departFlight(flight.flightNumber)}>Depart <ArrowUpRight size={13} /></button> : <span className="departed-label">IN AIR</span>}</td>
                  </tr>;
                })}</tbody>
              </table>
              {!flights.length && <div className="empty-state"><Plane size={19} /><p>No active flights</p></div>}
            </div>
          </section>

          <section className="data-section package-section">
            <div className="data-heading"><div><p className="eyebrow-small">SHIPMENT REGISTER <span> / TRACKING</span></p><h2>Packages <span className="heading-count">{packages.length}</span></h2></div><div className="table-note"><Clock3 size={14} /> STATUS DERIVED FROM FLIGHT PROGRESS</div></div>
            <div className="table-scroll">
              <table className="data-table package-table">
                <thead><tr><th>Tracking</th><th>Shipment</th><th>Route</th><th>Weight</th><th>Declared value</th><th>Status</th><th>Flight legs</th></tr></thead>
                <tbody>{packages.map((shipment) => <tr key={shipment.trackingNumber}>
                  <td className="tracking-code">{shipment.trackingNumber}</td>
                  <td><span className="shipment-name">{shipment.label || "Unlabelled cargo"}</span><small className="category-name">{shipment.category}{shipment.dangerous ? " · DANGEROUS" : ""}</small></td>
                  <td><span className="route-codes">{shipment.source}<span>→</span>{shipment.destination}</span></td>
                  <td className="numeric-cell">{formatWeight(shipment.weight)}</td>
                  <td className="fare">{Number(shipment.price).toFixed(2)}</td>
                  <td><StatusTag status={shipment.status} /></td>
                  <td className="flight-legs">{(shipment.flights || []).join(" · ") || "-"}</td>
                </tr>)}</tbody>
              </table>
              {!packages.length && <div className="empty-state"><PackageCheck size={19} /><p>No packages match this search</p></div>}
            </div>
          </section>
        </section>
      </div>
      <footer className="page-footer"><span>WAYLINE FREIGHT OPERATIONS</span><span><span className="footer-pulse" /> DATA REFRESHED ON ACTION</span><span>UTC <ArrowUpRight size={12} /></span></footer>
    </main>
  );
}
