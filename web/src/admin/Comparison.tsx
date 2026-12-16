import { useState, type ReactNode } from "react";
import type { Workspace } from "../api/contracts";
import type { RankedMember } from "../api/intelligence";
import { useSession } from "../session/SessionProvider";
import { useResource } from "../shared/hooks";
import { ErrorNotice, Loading, EmptyState } from "../shared/Feedback";
import { ArrowUp, ArrowUpRight } from "lucide-react";
import "./comparison.css";

const models = ["Rules", "Fuzzy", "Isolation Forest", "Hybrid"];
const short = (value: string) => value.slice(0, 8).toUpperCase();
const percent = (value: number) => (100 * value).toFixed(1) + "%";

type Props = {
  workspace: Workspace;
  timeline: (row: RankedMember) => ReactNode;
};

export function Comparison({ workspace, timeline }: Props) {
  const { api } = useSession();
  const [day, changeDay] = useState("");
  const [budget, changeBudget] = useState(5);
  const [sort, sortBy] = useState(3);
  const [member, inspect] = useState("");
  const [filter, show] = useState("all");
  const { data, error, refresh } = useResource(
    (signal) => api.rankings(workspace.id, day, budget, signal),
    [workspace.id, api, day, budget],
  );
  const result = data?.comparison;
  const rows =
    result?.rows
      .filter((row) => {
        const count = row.ranks.filter((n) => n <= budget).length;
        return (
          filter === "all" || (filter === "unique" ? count === 1 : count < 4)
        );
      })
      .sort((a, b) => a.ranks[sort] - b.ranks[sort]) ?? [];
  const row = rows.find((item) => item.member === member);
  return (
    <>
      <section className="surface intel-panel compare">
        <div className="compare-top">
          <div>
            <h2>Four rankings, one shortlist</h2>
            <p>One observation per member · {workspace.timeZone}</p>
          </div>
          <div className="compare-inputs">
            <label>
              Workspace day
              <input
                type="date"
                value={day || data?.date || ""}
                max={data?.today}
                onChange={(e) => {
                  inspect("");
                  changeDay(e.target.value);
                }}
              />
            </label>
            <label>
              Review budget
              <select
                value={budget}
                onChange={(e) => {
                  inspect("");
                  changeBudget(Number(e.target.value));
                }}
              >
                {[5, 10, 20, 50].map((n) => (
                  <option key={n} value={n}>
                    Top {n}
                  </option>
                ))}
              </select>
            </label>
          </div>
        </div>
        {error ? (
          <ErrorNotice error={error} onRetry={refresh} />
        ) : !result || !data ? (
          <Loading>Comparing rankings…</Loading>
        ) : (
          <>
            <div className="compare-counts">
              <span>
                <b>{result.eligible}</b> eligible members
              </span>
              <span>
                <b>{result.common}</b> selected by all four
              </span>
              <span>
                <b>{result.rows.length - result.common}</b> with differing
                selections
              </span>
              <span>
                <b>{result.pending}</b> awaiting scores
              </span>
            </div>
            {!result.rows.length ? (
              <EmptyState title="No complete observations">
                Choose another day or refresh after inference.
              </EmptyState>
            ) : (
              <>
                <div className="compare-top">
                  <p>
                    Shaded ranks fall within budget. Select a model to sort.
                  </p>
                  <select
                    aria-label="Show members"
                    value={filter}
                    onChange={(e) => {
                      inspect("");
                      show(e.target.value);
                    }}
                  >
                    <option value="all">All shortlisted</option>
                    <option value="different">Disagreements</option>
                    <option value="unique">One model only</option>
                  </select>
                </div>
                <div className="compare-scroll">
                  <table>
                    <thead>
                      <tr>
                        <th>Member</th>
                        {models.map((name, i) => (
                          <th
                            key={name}
                            aria-sort={sort === i ? "ascending" : "none"}
                          >
                            <button aria-label={name} onClick={() => sortBy(i)}>
                              {i === 2 ? (
                                <>
                                  <span className="rank-wide">
                                    Isolation Forest
                                  </span>
                                  <span className="rank-narrow">Forest</span>
                                </>
                              ) : (
                                name
                              )}
                              {sort === i && <ArrowUp size={14} />}
                            </button>
                          </th>
                        ))}
                      </tr>
                    </thead>
                    <tbody>
                      {rows.map((item) => (
                        <tr
                          key={item.member}
                          className={row === item ? "current" : ""}
                        >
                          <th>
                            <button
                              aria-label={
                                "Inspect member " + short(item.member)
                              }
                              aria-pressed={row === item}
                              onClick={() =>
                                inspect(row === item ? "" : item.member)
                              }
                            >
                              {short(item.member)} <ArrowUpRight size={14} />
                            </button>
                          </th>
                          {item.ranks.map((rank, i) => (
                            <td key={i}>
                              <span className={rank <= budget ? "chosen" : ""}>
                                {rank <= budget ? "#" : ""}
                                {rank}
                              </span>
                            </td>
                          ))}
                        </tr>
                      ))}
                    </tbody>
                    <tfoot>
                      <tr>
                        <th>Exclusive picks</th>
                        {result.unique.map((n, i) => (
                          <td key={i}>{n}</td>
                        ))}
                      </tr>
                      <tr>
                        <th>Shared with {models[sort]}</th>
                        {result.overlaps[sort].map((n, i) => (
                          <td key={i}>{n}</td>
                        ))}
                      </tr>
                    </tfoot>
                  </table>
                </div>
                {rows.length === 0 && <p>No members match this filter.</p>}
                {row && (
                  <div className="breakdown">
                    <div className="compare-top">
                      <h3>Hybrid breakdown</h3>
                      <strong>
                        {short(row.member)} · {percent(row.scores[3])}
                      </strong>
                    </div>
                    {row.percentiles.map((value, i) => (
                      <div className="term" key={i}>
                        <strong>{models[i]}</strong>
                        <span>Raw {row.scores[i].toFixed(2)}</span>
                        <span>
                          {percent(value)} × {percent(result.weights[i])}
                        </span>
                        <meter
                          min={0}
                          max={1}
                          value={value * result.weights[i]}
                          aria-label={models[i] + " contribution"}
                        />
                        <b>{percent(value * result.weights[i])}</b>
                      </div>
                    ))}
                    <p>
                      Each raw score becomes a percentile against the frozen
                      calibration sample. The weighted sum is a ranking score.
                      Only rules can open an investigation.
                    </p>
                  </div>
                )}
              </>
            )}
            <p className="compare-note">
              Read only · {result.version} · {result.forestVersion} · Snapshot{" "}
              {new Date(data.snapshot)
                .toISOString()
                .slice(0, 19)
                .replace("T", " ")}{" "}
              UTC
            </p>
          </>
        )}
      </section>
      {row && timeline(row)}
    </>
  );
}
