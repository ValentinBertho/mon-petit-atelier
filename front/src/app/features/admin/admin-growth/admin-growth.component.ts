import { Component, OnInit, inject } from '@angular/core';
import { CommonModule } from '@angular/common';
import { RouterLink } from '@angular/router';
import { Observable } from 'rxjs';
import {
  AdminGrowthService, KpiHistory, NpsSummary, Origins, OriginRow, Trials, TrialFunnel, Versions
} from '../../../core/services/admin-growth.service';
import { ToastService } from '../../../shared/components/toast/toast.service';
import { barHeights, npsGroup, share } from './growth-calc';

/** Un bloc de la page : il se charge et échoue seul, et dit quand il est en erreur. */
interface Block<T> {
  loading: boolean;
  error: boolean;
  data: T | null;
}

function emptyBlock<T>(): Block<T> {
  return { loading: true, error: false, data: null };
}

@Component({
  selector: 'app-admin-growth',
  standalone: true,
  imports: [CommonModule, RouterLink],
  templateUrl: './admin-growth.component.html',
  styleUrl: './admin-growth.component.scss'
})
export class AdminGrowthComponent implements OnInit {
  private growth = inject(AdminGrowthService);
  private toast = inject(ToastService);

  origins: Block<Origins> = emptyBlock();
  trials: Block<Trials> = emptyBlock();
  nps: Block<NpsSummary> = emptyBlock();
  versions: Block<Versions> = emptyBlock();
  history: Block<KpiHistory> = emptyBlock();

  originView: 'referrals' | 'campaigns' = 'referrals';
  npsDays = 365;
  readonly npsPeriods = [{ days: 90, label: '3 mois' }, { days: 365, label: '1 an' }, { days: 730, label: '2 ans' }];
  downloading = false;

  ngOnInit(): void {
    this.refreshAll();
  }

  refreshAll(): void {
    this.loadOrigins();
    this.loadTrials();
    this.loadNps();
    this.loadVersions();
    this.loadHistory();
  }

  loadOrigins(): void { this.load(this.origins, this.growth.origins()); }
  loadTrials(): void { this.load(this.trials, this.growth.trials()); }
  loadNps(): void { this.load(this.nps, this.growth.nps(this.npsDays)); }
  loadVersions(): void { this.load(this.versions, this.growth.versions()); }
  loadHistory(): void { this.load(this.history, this.growth.history()); }

  setNpsDays(days: number): void {
    this.npsDays = days;
    this.loadNps();
  }

  private load<T>(block: Block<T>, source: Observable<T>): void {
    block.loading = true;
    block.error = false;
    source.subscribe({
      next: data => { block.data = data; block.loading = false; },
      error: () => { block.data = null; block.error = true; block.loading = false; }
    });
  }

  // ── Origine ──
  get originRows(): OriginRow[] {
    return this.originView === 'referrals' ? this.origins.data?.referrals ?? [] : this.origins.data?.campaigns ?? [];
  }

  activeRate(row: OriginRow): string {
    const s = share(row.activeAt30Days, row.eligible);
    return s === null ? '—' : `${s} %`;
  }

  // ── Essais ──
  funnelSteps(f: TrialFunnel): { label: string; value: number; rate: number | null }[] {
    return [
      { label: 'Essais ouverts', value: f.trials, rate: null },
      { label: 'Essais utilisés', value: f.used, rate: share(f.used, f.trials) },
      { label: 'Demandes d\'atelier', value: f.requests, rate: share(f.requests, f.trials) },
      { label: 'Ateliers actifs', value: f.activeGarages, rate: share(f.activeGarages, f.trials) }
    ];
  }

  // ── Avis ──
  bars(distribution: number[]): number[] { return barHeights(distribution); }
  group(score: number): string { return npsGroup(score); }

  // ── Versions ──
  roleLabel(role: string): string {
    return role === 'GARAGE_OWNER' ? 'Gérant' : role === 'MECHANIC' ? 'Mécanicien' : role;
  }

  // ── Historique ──
  formatValue(key: string, value: number | undefined): string {
    if (value === undefined || value === null) return '—';
    if (key === 'invoices_issued') {
      return new Intl.NumberFormat('fr-FR', { style: 'currency', currency: 'EUR', maximumFractionDigits: 0 }).format(value);
    }
    return new Intl.NumberFormat('fr-FR', { maximumFractionDigits: 0 }).format(value);
  }

  get historyRows() {
    return [...(this.history.data?.weeks ?? [])].reverse();
  }

  downloadCsv(): void {
    if (this.downloading) return;
    this.downloading = true;
    this.growth.historyCsv().subscribe({
      next: blob => {
        const url = URL.createObjectURL(blob);
        const a = document.createElement('a');
        a.href = url;
        a.download = `historique-hebdomadaire-${new Date().toISOString().slice(0, 10)}.csv`;
        a.click();
        URL.revokeObjectURL(url);
        this.downloading = false;
        this.toast.success('Historique téléchargé');
      },
      error: () => {
        this.downloading = false;
        this.toast.error('Téléchargement impossible, réessayez');
      }
    });
  }
}
