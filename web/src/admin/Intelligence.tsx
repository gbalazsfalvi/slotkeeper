import { useState } from "react";
import {
  ChartNoAxesCombined,
  RefreshCw,
  Search,
  ArrowRight,
  Timer,
  History,
  ListFilter,
  Files,
  ListOrdered,
  ExternalLink,
} from "lucide-react";
import { useSession } from "../session/SessionProvider";
import type { Room, Workspace } from "../api/contracts";
import type { Assessment, Overview } from "../api/intelligence";
import { useResource } from "../shared/hooks";
import { ErrorNotice, Loading, EmptyState } from "../shared/Feedback";
import { timeLabel, instantDateLabel } from "../shared/time";
import { ActivityView } from "./ActivityView";
import "./intelligence.css";
import { Comparison } from "./Comparison";

type Props = { workspace: Workspace; rooms: Room[] };
const title = (text: string) =>
  text
    .replaceAll("_", " ")
    .toLowerCase()
    .replace(/^./, (c) => c.toUpperCase());
const reference = (id: string) => "Member " + id.slice(0, 8).toUpperCase();
const date = (v: string, w: Workspace) =>
  instantDateLabel(v, w.timeZone) + " · " + timeLabel(v, w.timeZone);
// Only the local distributed gateway runs alongside the read-only observer.
const distributedDemo = window.location.origin === "http://127.0.0.1:4208";
const kafkaLive =
  "http://localhost:8087/ui/clusters/slotkeeper/all-topics/slotkeeper.booking-analytics.v1/messages?limit=100&mode=TAILING";

const views = [
  ["History", History],
  ["Intelligence", ChartNoAxesCombined],
  ["Event explorer", Search],
  ["Investigations", Files],
  ["Model comparison", ListOrdered],
] as const;

export function ActivityHub(props: Props) {
  const { api } = useSession();
  const [view, setView] = useState(0);
  const [revision, setRevision] = useState(0);
  const info = useResource(
    (signal) => api.overview(props.workspace.id, signal),
    [api, props.workspace.id, revision],
  );
  const available = info.data?.enabled || view !== 0;
  return (
    <>
      {available && (
        <div className="intel-tabs">
          {views.map(([name, Icon], i) => (
            <button
              type="button"
              key={name}
              aria-pressed={i === view}
              onClick={() => {
                setView(i);
                if (i === 1) info.refresh();
              }}
            >
              <Icon size={16} />
              {name}
            </button>
          ))}
          {distributedDemo && (
            <a
              className="intel-live"
              href={kafkaLive}
              target="_blank"
              rel="noopener noreferrer"
            >
              Watch Kafka live <ExternalLink size={15} aria-hidden="true" />
            </a>
          )}
          <button
            aria-label="Refresh insights"
            onClick={() => setRevision((n) => n + 1)}
          >
            <RefreshCw size={15} />
          </button>
        </div>
      )}
      {view === 0 ? (
        <ActivityView {...props} />
      ) : (
        <div className="intel" key={revision}>
          {info.error ? (
            <ErrorNotice error={info.error} onRetry={info.refresh} />
          ) : info.data?.enabled === false ? (
            <EmptyState title="Intelligence unavailable">
              Return to History for committed bookings.
            </EmptyState>
          ) : !info.data?.enabled ? (
            <Loading>Checking insights…</Loading>
          ) : (
            <>
              {info.data.unavailable.length > 0 && (
                <p role="status" className="intel-warning">
                  Delayed updates · {info.data.unavailable.join(", ")}. Booking
                  history remains available.
                </p>
              )}
              {view === 1 && (
                <Summary
                  {...props}
                  data={info.data}
                  review={() => setView(3)}
                />
              )}
              {view === 2 && <Explorer {...props} />}
              {view === 3 && <Investigations {...props} />}
              {view === 4 && (
                <Comparison
                  key={props.workspace.id}
                  workspace={props.workspace}
                  timeline={(row) => (
                    <Explorer
                      {...props}
                      key={row.member}
                      member={row.member}
                      at={row.observed}
                    />
                  )}
                />
              )}
            </>
          )}
        </div>
      )}
    </>
  );
}

function Summary({
  data,
  workspace: w,
  rooms,
  review,
}: Props & { data: Overview; review: () => void }) {
  const s = data.summary;
  if (!s)
    return (
      <EmptyState title="Search is catching up">
        Check back shortly or open History for committed bookings.
      </EmptyState>
    );
  const amount = (kind: string) =>
    s.kinds.buckets.find((b) => b.key === kind)?.amount.value ?? 0;
  const rejected = s.kinds.buckets
    .filter((b) => /LIMITED|UNAVAILABLE|QUOTA/.test(b.key))
    .reduce((sum, b) => sum + b.amount.value, 0);
  const trend = s.trend.buckets;
  const peak = Math.max(1, ...trend.map((b) => b.amount.value));
  const total = trend.reduce((sum, b) => sum + b.amount.value, 0);
  const cards = [
    ["Holds", amount("HOLD_CREATED")],
    ["Confirmed", amount("CONFIRMED")],
    ["Expired", amount("EXPIRED")],
    ["Cancelled", amount("CANCELLED")],
    ["Rejected", rejected],
  ];
  return (
    <>
      <div className="intel-meta">
        <span className="section-kicker">LAST 24 HOURS</span>
        <span>
          {data.pipeline.latest
            ? "Last indexed " + date(data.pipeline.latest, w)
            : "Awaiting events"}{" "}
          · {data.pipeline.pending} pending · {data.pipeline.failed} failed
        </span>
      </div>
      <div className="intel-metrics surface">
        {cards.map(([name, n]) => (
          <div key={name}>
            <span>{name}</span>
            <strong>{n}</strong>
          </div>
        ))}
      </div>
      <div className="intel-grid">
        <article className="surface intel-panel">
          <span className="section-kicker">EVENT VOLUME</span>
          <h2>Hourly activity</h2>
          <div className="intel-chart" aria-label="Activity per hour">
            {trend.map((b) => (
              <div
                key={b.key}
                title={
                  date(b.key_as_string, w) + " · " + b.amount.value + " events"
                }
              >
                <span>{b.amount.value || ""}</span>
                <i
                  style={{ height: Math.max(1, (135 * b.amount.value) / peak) }}
                />
              </div>
            ))}
          </div>
          <div className="intel-meta">
            <span>
              {trend.length
                ? timeLabel(trend[0].key_as_string, w.timeZone)
                : "No activity"}
            </span>
            <span>
              {total} events · {w.timeZone}
            </span>
            <span>
              {trend.length
                ? timeLabel(trend[trend.length - 1].key_as_string, w.timeZone)
                : ""}
            </span>
          </div>
        </article>
        <aside className="intel-queue">
          <Files size={24} />
          <div>
            <strong>{data.open}</strong>
            <h2>Active investigations</h2>
            <p>Review flagged patterns before drawing conclusions.</p>
          </div>
          <button onClick={review}>
            Open queue <ArrowRight size={17} />
          </button>
        </aside>
      </div>
      <div className="intel-grid">
        <article className="surface intel-panel">
          <h2>Most active rooms</h2>
          {s.rooms.buckets.map((b) => (
            <p className="intel-meta" key={b.key}>
              <span>
                {rooms.find((r) => r.id === b.key)?.name ?? "Unlisted room"}
              </span>
              <b>{b.doc_count} events</b>
            </p>
          ))}
        </article>
        <article className="surface intel-panel">
          <h2>Outcome mix</h2>
          {cards.slice(1, 4).map(([k, v]) => (
            <p key={k} className="intel-meta">
              {k}
              <b>
                {amount("CONFIRMED") + amount("EXPIRED") + amount("CANCELLED")
                  ? Math.round(
                      (Number(v) * 100) /
                        (amount("CONFIRMED") +
                          amount("EXPIRED") +
                          amount("CANCELLED")),
                    ) + "%"
                  : "—"}
              </b>
            </p>
          ))}
          <small>
            Share of outcome events. A confirmed booking can later be cancelled.
          </small>
        </article>
      </div>
    </>
  );
}

function Pager({
  page,
  move,
  more,
}: {
  page: number;
  move: (page: number) => void;
  more: boolean;
}) {
  return page || more ? (
    <div className="pagination">
      <button
        className="button button-secondary"
        disabled={!page}
        onClick={() => move(page - 1)}
      >
        Previous
      </button>
      Page {page + 1}
      <button
        className="button button-secondary"
        disabled={!more}
        onClick={() => move(page + 1)}
      >
        Next
      </button>
    </div>
  ) : null;
}
function Explorer({
  workspace: w,
  rooms,
  member,
  at,
}: Props & { member?: string; at?: string }) {
  const { api } = useSession();
  const [filters, setFilters] = useState("");
  const [page, move] = useState(0);
  const events = useResource(
    (signal) => {
      const query = new URLSearchParams(filters);
      query.set("page", String(page));
      if (member && at) {
        query.set("member", member);
        query.set("from", new Date(Date.parse(at) - 3599999).toISOString());
        query.set("to", new Date(Date.parse(at) + 999).toISOString());
      }
      return api.events(w.id, query, signal);
    },
    [w.id, api, page, filters, member, at],
  );
  return (
    <section className="surface intel-panel">
      <h2>{member ? "Hour leading to this assessment" : "Event explorer"}</h2>
      {distributedDemo && !member && (
        <p className="intel-trace-hint">
          Open Watch Kafka live before booking. Match the message value to the
          event ID below after refreshing this view.
        </p>
      )}
      {!member && (
        <form
          className="intel-filters"
          onSubmit={(e) => {
            e.preventDefault();
            const params = new URLSearchParams();
            for (const [k, v] of new FormData(e.currentTarget))
              if (v)
                params.set(
                  k,
                  k === "from" || k === "to"
                    ? new Date(String(v)).toISOString()
                    : k === "member"
                      ? String(v).toLowerCase()
                      : String(v),
                );
            move(0);
            setFilters(params.toString());
          }}
        >
          <label>
            Event type
            <select name="kind">
              <option value="">All events</option>
              {[
                "HOLD_CREATED",
                "CONFIRMED",
                "EXPIRED",
                "CANCELLED",
                "QUOTA_EXCEEDED",
                "ADMISSION_LIMITED",
                "SLOT_UNAVAILABLE",
                "RATE_LIMITED",
              ].map((k) => (
                <option key={k} value={k}>
                  {title(k)}
                </option>
              ))}
            </select>
          </label>
          <label>
            Room
            <select name="room">
              <option value="">All rooms</option>
              {rooms.map((r) => (
                <option key={r.id} value={r.id}>
                  {r.name}
                </option>
              ))}
            </select>
          </label>
          <label>
            Outcome
            <select name="outcome">
              <option value="">All outcomes</option>
              <option value="APPLIED">Applied</option>
              <option value="REJECTED">Rejected</option>
            </select>
          </label>
          <label>
            Member reference
            <input
              name="member"
              pattern="[0-9a-fA-F]{24}"
              placeholder="24-character ID"
            />
          </label>
          <label>
            From · device time
            <input type="datetime-local" name="from" />
          </label>
          <label>
            To · device time
            <input name="to" type="datetime-local" />
          </label>
          <button className="button button-primary">
            <ListFilter size={16} />
            Apply filters
          </button>
        </form>
      )}
      {events.error ? (
        <ErrorNotice error={events.error} onRetry={events.refresh} />
      ) : events.loading ? (
        <Loading>Searching…</Loading>
      ) : !events.data?.items.length ? (
        <p>No events in this selection.</p>
      ) : (
        events.data.items.map((e) => (
          <div className="intel-event" key={e.id}>
            <strong>
              {title(e.kind)}
              {e.amount > 1 ? " × " + e.amount : ""}
            </strong>
            <span>{rooms.find((r) => r.id === e.room)?.name ?? "—"}</span>
            {!member && <code>{e.member}</code>}
            <time>{date(e.happened, w)}</time>
            {distributedDemo && !member && (
              <span className="intel-trace">
                <span>Event ID</span>
                <code>{e.id}</code>
              </span>
            )}
          </div>
        ))
      )}
      <Pager page={page} move={move} more={!!events.data?.hasMore} />
    </section>
  );
}

function Investigations(props: Props) {
  const { api } = useSession();
  const w = props.workspace;
  const [observations, switchMode] = useState(false);
  const [page, move] = useState(0);
  const [selected, select] = useState("");
  const list = useResource(
    (signal) => api.cases(w.id, page, observations, signal),
    [api, w.id, page, observations],
  );
  const current =
    list.data?.items.find((i) => i.id === selected) ?? list.data?.items[0];
  return (
    <>
      <div className="intel-tabs">
        {["Rule alerts", "Model observations"].map((text, index) => (
          <button
            key={text}
            aria-pressed={observations === !!index}
            onClick={() => {
              switchMode(!!index);
              move(0);
              select("");
            }}
          >
            {text}
          </button>
        ))}
      </div>
      {list.error ? (
        <ErrorNotice error={list.error} onRetry={list.refresh} />
      ) : list.loading ? (
        <Loading>Loading assessments…</Loading>
      ) : !current ? (
        <EmptyState title="No assessments">
          New activity will appear here.
        </EmptyState>
      ) : (
        <div className="intel-cases">
          <div>
            <aside className="surface intel-list">
              {list.data?.items.map((c) => (
                <button
                  key={c.id}
                  onClick={() => select(c.id)}
                  aria-pressed={current.id === c.id}
                >
                  <strong>{reference(c.member)}</strong>
                  <span>{date(c.observed, w)}</span>
                  <b>{title(c.disposition ?? c.state)}</b>
                </button>
              ))}
            </aside>
            <Pager page={page} more={!!list.data?.hasMore} move={move} />
          </div>
          <Details
            {...props}
            item={current}
            key={current.id}
            after={() => {
              select(current.id);
              list.refresh();
            }}
          />
        </div>
      )}
    </>
  );
}
function Details({
  item: c,
  after,
  ...props
}: Props & { item: Assessment; after: () => void }) {
  const { api } = useSession();
  const [pending, setPending] = useState(false);
  const [error, fail] = useState<unknown>();
  const e = c.evidence;
  const scores = [
    ["Rules", e.rules, 90],
    ["Fuzzy inference", e.fuzzy.score, 87],
    ["Isolation Forest", c.forest?.score, 60.68684725732898],
  ] as const;
  async function decide(action: string) {
    setPending(true);
    fail(undefined);
    try {
      await api.decision(props.workspace.id, c.id, c.version, action);
      after();
    } catch (err) {
      fail(err);
    } finally {
      setPending(false);
    }
  }
  return (
    <div className="intel-detail">
      <article className="surface intel-panel">
        <div className="intel-meta">
          <span className="section-kicker">
            {title(c.disposition ?? c.state)}
          </span>
          <span>{date(c.observed, props.workspace)}</span>
        </div>
        <h2>{reference(c.member)}</h2>
        <p>
          One hour of activity · Only the rule engine opens cases. Scores are
          signals, not probabilities.
        </p>
        {scores.map(([name, value, cut], i) => (
          <div className="intel-score" key={name}>
            <strong>{name}</strong>
            <div>
              <i style={{ width: (value ?? 0) + "%" }} />
              <em style={{ left: cut + "%" }} />
            </div>
            <b>{value === undefined ? "Pending" : value.toFixed(1)}</b>
            <span>
              {value === undefined
                ? "Waiting"
                : (i === 2 ? value >= cut : value > cut)
                  ? "Flagged"
                  : "Below cutoff"}
            </span>
          </div>
        ))}
        <small>
          Vertical lines mark the operating cutoffs. {e.version} ·{" "}
          {c.forest?.version ?? "Awaiting model"}
        </small>
        <h3>
          <Timer size={15} /> Behaviour by window
        </h3>
        <div className="intel-window">
          <b>Observation</b>
          <b>10 min</b>
          <b>1 h</b>
          <b>24 h</b>
        </div>
        {(
          [
            "holds",
            "expired",
            "confirmed",
            "cancelled",
            "repeats",
            "rejected",
            "rooms",
            "meanGap",
            "deviation",
          ] as const
        ).map((key) => (
          <div className="intel-window" key={key}>
            <span>
              {key === "meanGap"
                ? "Mean gap (s)"
                : key === "deviation"
                  ? "Gap SD (s)"
                  : title(key)}
            </span>
            {[e.shortWindow, e.hour, e.day].map((f, i) => (
              <b key={i}>{Math.round(f[key])}</b>
            ))}
          </div>
        ))}
        <details>
          <summary>Why these scores?</summary>
          <p>Rule points before capping</p>
          {Object.entries(e.contributions).map(([k, v]) => (
            <span className="intel-token" key={k}>
              {k} +{v}
            </span>
          ))}
          <p>Fuzzy rule strengths</p>
          {Object.entries(e.fuzzy.weights).map(([k, v]) => (
            <span className="intel-token" key={k}>
              {k} {v.toFixed(2)}
            </span>
          ))}
          {c.forest && (
            <p>
              Normal training medians · {c.forest.median[0]} holds,{" "}
              {c.forest.median[1]} expirations, {c.forest.median[4]} repeats.
              These comparisons describe context, not feature attribution.
            </p>
          )}
        </details>
        {error ? <ErrorNotice error={error} onRetry={after} /> : null}
        <div className="intel-actions">
          {c.state === "OPEN" ? (
            <button
              className="button button-primary"
              disabled={pending}
              onClick={() => decide("START")}
            >
              Start review
            </button>
          ) : (
            c.state === "IN_REVIEW" &&
            ["EXPECTED", "SUSPICIOUS", "INCONCLUSIVE"].map((k) => (
              <button
                className="button button-secondary"
                key={k}
                disabled={pending}
                onClick={() => decide(k)}
              >
                Close · {title(k)}
              </button>
            ))
          )}
        </div>
      </article>
      <Explorer {...props} member={c.member} at={c.observed} />
    </div>
  );
}
