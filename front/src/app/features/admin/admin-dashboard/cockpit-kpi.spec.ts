import { kpiTargetMet, kpiTrend, sparkline } from './cockpit-kpi';
import { CockpitKpi } from '../../../core/services/admin-cockpit.service';

function kpi(partial: Partial<CockpitKpi>): CockpitKpi {
  return { key: 'k', label: 'K', unit: 'count', better: 'up', help: '', target: null, error: null, ...partial };
}

describe('cockpit-kpi', () => {
  it('une hausse est bonne pour un indicateur à faire monter, mauvaise pour les erreurs', () => {
    expect(kpiTrend(kpi({ value: 6, previous: 4 })).good).toBeTrue();
    expect(kpiTrend(kpi({ value: 6, previous: 4 })).percent).toBe(50);
    expect(kpiTrend(kpi({ value: 6, previous: 4, better: 'down' })).good).toBeFalse();
    expect(kpiTrend(kpi({ value: 3, previous: 3 })).good).toBeNull();
    expect(kpiTrend(kpi({ value: 3, previous: 0 })).percent).toBeNull();
  });

  it('la cible est un minimum, ou un maximum pour les erreurs', () => {
    expect(kpiTargetMet(kpi({ value: 10, target: 10 }))).toBeTrue();
    expect(kpiTargetMet(kpi({ value: 9, target: 10 }))).toBeFalse();
    expect(kpiTargetMet(kpi({ value: 2, target: 5, better: 'down' }))).toBeTrue();
    expect(kpiTargetMet(kpi({ value: 2 }))).toBeNull();
  });

  it('la courbe tient dans sa boîte, la cible comprise', () => {
    const s = sparkline([0, 5, 10], 20, 100, 30);
    expect(s.points.split(' ').length).toBe(3);
    expect(s.lastX).toBeCloseTo(97);
    expect(s.targetY).toBeCloseTo(3);
    expect(s.lastY).toBeGreaterThan(s.targetY!);
  });
});
