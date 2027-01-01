import { useEffect, useState } from "react";

// Petits graphiques en SVG / CSS, sans bibliothèque externe.

function useReady(dep) {
  const [ready, setReady] = useState(false);
  useEffect(() => {
    setReady(false);
    const t = setTimeout(() => setReady(true), 60);
    return () => clearTimeout(t);
  }, [dep]);
  return ready;
}

/* ---------- Courbe (évolution du taux de placement) ---------- */
function smoothPath(pts) {
  let d = `M${pts[0][0]},${pts[0][1]}`;
  for (let i = 0; i < pts.length - 1; i++) {
    const p0 = pts[i - 1] || pts[i];
    const p1 = pts[i];
    const p2 = pts[i + 1];
    const p3 = pts[i + 2] || p2;
    const c1x = p1[0] + (p2[0] - p0[0]) / 6;
    const c1y = p1[1] + (p2[1] - p0[1]) / 6;
    const c2x = p2[0] - (p3[0] - p1[0]) / 6;
    const c2y = p2[1] - (p3[1] - p1[1]) / 6;
    d += ` C${c1x},${c1y} ${c2x},${c2y} ${p2[0]},${p2[1]}`;
  }
  return d;
}

export function LineChart({ labels, values, unit = "%", id = "lc", max = 100 }) {
  const W = 640, H = 230, L = 38, R = 14, T = 16, B = 30;
  const [hover, setHover] = useState(null);
  const ready = useReady(values.join());

  const x = (i) => L + (i * (W - L - R)) / (values.length - 1);
  const y = (v) => T + (1 - v / max) * (H - T - B);
  const pts = values.map((v, i) => [x(i), y(v)]);
  const line = smoothPath(pts);
  const area = `${line} L${x(values.length - 1)},${H - B} L${x(0)},${H - B} Z`;
  const active = hover ?? values.length - 1;

  return (
    <svg className="lc" viewBox={`0 0 ${W} ${H}`} role="img" aria-label="Candidatures par mois">
      <defs>
        <linearGradient id={`${id}-fill`} x1="0" y1="0" x2="0" y2="1">
          <stop offset="0%" stopColor="#ff5c5c" stopOpacity="0.45" />
          <stop offset="100%" stopColor="#ff5c5c" stopOpacity="0" />
        </linearGradient>
      </defs>

      {[0, 0.25, 0.5, 0.75, 1].map((k) => Math.round(k * max)).map((g) => (
        <g key={g}>
          <line x1={L} x2={W - R} y1={y(g)} y2={y(g)} className="lc__grid" />
          <text x={L - 8} y={y(g) + 4} className="lc__ylabel" textAnchor="end">
            {g}
          </text>
        </g>
      ))}
      {labels.map((l, i) => (
        <text key={l} x={x(i)} y={H - 8} className="lc__xlabel" textAnchor="middle">
          {l}
        </text>
      ))}

      <path d={area} fill={`url(#${id}-fill)`} className={`lc__area ${ready ? "is-on" : ""}`} />
      <path d={line} className={`lc__line ${ready ? "is-on" : ""}`} pathLength="1" />

      {/* point actif + info-bulle */}
      <line x1={x(active)} x2={x(active)} y1={T} y2={H - B} className="lc__cursor" />
      <circle cx={x(active)} cy={y(values[active])} r="6" className="lc__dot" />
      <g transform={`translate(${Math.min(Math.max(x(active), 44), W - 44)},${Math.max(y(values[active]) - 18, 14)})`}>
        <rect x="-34" y="-17" width="68" height="24" rx="8" className="lc__tip" />
        <text textAnchor="middle" y="0" className="lc__tiptext">
          {labels[active]} · {values[active]}
          {unit}
        </text>
      </g>

      {/* zones de survol */}
      {values.map((_, i) => (
        <rect
          key={i}
          x={x(i) - (W - L - R) / (values.length - 1) / 2}
          y={T}
          width={(W - L - R) / (values.length - 1)}
          height={H - T - B}
          fill="transparent"
          onMouseEnter={() => setHover(i)}
          onMouseLeave={() => setHover(null)}
        />
      ))}
    </svg>
  );
}

/** Les plus grandes parts, le reste regroupé : le total reste juste. */
// eslint-disable-next-line react-refresh/only-export-components
export const regrouper = (items, n, autres) =>
  items.length <= n ? items : [...items.slice(0, n - 1), { label: autres, value: items.slice(n - 1).reduce((s, i) => s + i.value, 0) }];

/* ---------- Anneau (répartition) ---------- */
export const PALETTE = ["#b91f1f", "#e04b4b", "#f29a9a", "#6f0f14", "#c9a9ab", "#2a0d12"];

export function Donut({ items, cap = "entreprises" }) {
  const total = items.reduce((s, i) => s + i.value, 0);
  const ready = useReady(items.map((i) => i.value).join());
  let offset = 0;

  return (
    <div className="donut">
      <svg viewBox="0 0 42 42" className="donut__svg" role="img" aria-label="Répartition par secteur">
        <circle cx="21" cy="21" r="15.9155" className="donut__track" />
        {items.map((it, i) => {
          const pct = (it.value / total) * 100;
          const seg = (
            <circle
              key={it.label}
              cx="21"
              cy="21"
              r="15.9155"
              className="donut__seg"
              stroke={PALETTE[i % PALETTE.length]}
              strokeDasharray={`${ready ? Math.max(pct - 0.8, 0) : 0} ${100 - (ready ? Math.max(pct - 0.8, 0) : 0)}`}
              strokeDashoffset={-offset}
              style={{ transitionDelay: `${i * 90}ms` }}
            />
          );
          offset += pct;
          return seg;
        })}
        <text x="21" y="20.5" textAnchor="middle" className="donut__num">
          {total}
        </text>
        <text x="21" y="25.5" textAnchor="middle" className="donut__cap">
          {cap}
        </text>
      </svg>
      <ul className="donut__legend">
        {items.map((it, i) => (
          <li key={it.label}>
            <i style={{ background: PALETTE[i % PALETTE.length] }} />
            <span>{it.label}</span>
            <strong>{Math.round((it.value / total) * 100)}%</strong>
          </li>
        ))}
      </ul>
    </div>
  );
}

/* ---------- Barres horizontales ---------- */
export function BarList({ items, max, format = (v) => v, tone = "red", sub }) {
  const ready = useReady(items.map((i) => i.value).join());
  const top = max ?? Math.max(...items.map((i) => i.value));
  return (
    <ul className="bars">
      {items.map((it, i) => (
        <li key={it.label}>
          <div className="bars__head">
            <span>{it.label}</span>
            <strong>{format(it.value, it)}</strong>
          </div>
          <div className="bars__track">
            <i
              className={`bars__fill ${it.warn ? "is-warn" : ""} bars__fill--${tone}`}
              style={{ width: ready ? `${(it.value / top) * 100}%` : "0%", transitionDelay: `${i * 70}ms` }}
            />
          </div>
          {sub && <small>{sub(it)}</small>}
        </li>
      ))}
    </ul>
  );
}