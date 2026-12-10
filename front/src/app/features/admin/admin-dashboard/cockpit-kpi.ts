import { CockpitKpi } from '../../../core/services/admin-cockpit.service';

/** Écart avec la semaine d'avant, et s'il va dans le bon sens. */
export function kpiTrend(kpi: CockpitKpi): { delta: number; percent: number | null; good: boolean | null } {
  const value = kpi.value ?? 0;
  const previous = kpi.previous ?? 0;
  const delta = value - previous;
  const percent = previous > 0 ? Math.round((delta / previous) * 100) : null;
  if (delta === 0) return { delta, percent, good: null };
  return { delta, percent, good: kpi.better === 'up' ? delta > 0 : delta < 0 };
}

/** Cible atteinte ? {@code null} sans cible. Pour les erreurs, la cible est un maximum. */
export function kpiTargetMet(kpi: CockpitKpi): boolean | null {
  if (kpi.target === null || kpi.target === undefined || kpi.value === undefined) return null;
  return kpi.better === 'up' ? kpi.value >= kpi.target : kpi.value <= kpi.target;
}

export interface Sparkline {
  points: string;
  lastX: number;
  lastY: number;
  targetY: number | null;
}

/** Courbe de 12 semaines dans une boîte {@code width × height}, cible comprise dans l'échelle. */
export function sparkline(series: number[], target: number | null, width = 120, height = 32): Sparkline {
  const max = Math.max(1, ...series, target ?? 0);
  const pad = 3;
  const step = series.length > 1 ? (width - 2 * pad) / (series.length - 1) : 0;
  const y = (v: number) => height - pad - (v / max) * (height - 2 * pad);
  const coords = series.map((v, i) => [pad + i * step, y(v)]);
  const last = coords[coords.length - 1] ?? [pad, height - pad];
  return {
    points: coords.map(([x, yy]) => `${x.toFixed(1)},${yy.toFixed(1)}`).join(' '),
    lastX: last[0],
    lastY: last[1],
    targetY: target === null || target === undefined ? null : y(target)
  };
}
