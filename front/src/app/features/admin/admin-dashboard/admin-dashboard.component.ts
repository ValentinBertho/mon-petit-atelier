import { Component, OnInit, inject, HostListener } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { Observable } from 'rxjs';
import { AdminService } from '../../../core/services/admin.service';
import {
  AdminCockpitService, CockpitKpi, CockpitSignals, FeedItem, HealthItem
} from '../../../core/services/admin-cockpit.service';
import { CardComponent } from '../../../shared/components';
import { ToastService } from '../../../shared/components/toast/toast.service';
import { kpiTargetMet, kpiTrend, sparkline, Sparkline } from './cockpit-kpi';

/** Un bloc du cockpit : il se charge et échoue seul, et dit quand il est en erreur. */
interface Block<T> {
  loading: boolean;
  error: boolean;
  data: T | null;
}

function emptyBlock<T>(): Block<T> {
  return { loading: true, error: false, data: null };
}

@Component({
  selector: 'app-admin-dashboard',
  standalone: true,
  imports: [CommonModule, RouterLink, CardComponent, FormsModule],
  templateUrl: './admin-dashboard.component.html',
  styleUrl: './admin-dashboard.component.scss'
})
export class AdminDashboardComponent implements OnInit {
  private adminService = inject(AdminService);
  private cockpit = inject(AdminCockpitService);
  private toast = inject(ToastService);

  health: Block<HealthItem[]> = emptyBlock();
  kpis: Block<CockpitKpi[]> = emptyBlock();
  signals: Block<CockpitSignals> = emptyBlock();
  feed: Block<FeedItem[]> = emptyBlock();

  openHealthKey: string | null = null;
  editingTargetKey: string | null = null;
  targetInput: number | null = null;
  savingTarget = false;

  feedHours = 48;
  feedCategory = '';
  readonly feedCategories = [
    { key: '', label: 'Tout' },
    { key: 'inscriptions', label: 'Inscriptions' },
    { key: 'documents', label: 'Documents' },
    { key: 'clients', label: 'Clients' },
    { key: 'technique', label: 'Technique' },
    { key: 'securite', label: 'Sécurité' },
    { key: 'rgpd', label: 'RGPD' },
    { key: 'admin', label: 'Admin' }
  ];
  readonly today = new Date();

  // RAZ
  showResetConfirm = false;
  resetLoading = false;
  resetSuccess = false;
  resetError = '';
  resetPassword = '';

  @HostListener('document:keydown.escape')
  onEscape(): void {
    if (this.showResetConfirm) this.cancelReset();
    if (this.editingTargetKey) this.cancelTarget();
  }

  ngOnInit(): void {
    this.refreshAll();
  }

  refreshAll(): void {
    this.loadHealth();
    this.loadKpis();
    this.loadSignals();
    this.loadFeed();
  }

  loadHealth(): void { this.load(this.health, this.cockpit.health()); }
  loadKpis(): void { this.load(this.kpis, this.cockpit.kpis()); }
  loadSignals(): void { this.load(this.signals, this.cockpit.signals()); }
  loadFeed(): void { this.load(this.feed, this.cockpit.feed(this.feedHours, this.feedCategory)); }

  private load<T>(block: Block<T>, source: Observable<T>): void {
    block.loading = true;
    block.error = false;
    source.subscribe({
      next: data => { block.data = data; block.loading = false; },
      error: () => { block.data = null; block.error = true; block.loading = false; }
    });
  }

  // ── Santé ──
  toggleHealth(key: string): void {
    this.openHealthKey = this.openHealthKey === key ? null : key;
  }

  get openHealthItem(): HealthItem | null {
    return this.health.data?.find(i => i.key === this.openHealthKey) ?? null;
  }

  get healthOverall(): 'ok' | 'warn' | 'error' | 'unknown' {
    const items = this.health.data ?? [];
    if (items.some(i => i.status === 'error')) return 'error';
    if (items.some(i => i.status === 'warn')) return 'warn';
    if (items.some(i => i.status === 'unknown')) return 'unknown';
    return 'ok';
  }

  healthStatusLabel(status: string): string {
    return { ok: 'OK', warn: 'À surveiller', error: 'Problème', unknown: 'Inconnu' }[status] ?? status;
  }

  // ── Indicateurs ──
  trend(kpi: CockpitKpi) { return kpiTrend(kpi); }
  targetMet(kpi: CockpitKpi) { return kpiTargetMet(kpi); }
  spark(kpi: CockpitKpi): Sparkline { return sparkline(kpi.series ?? [], kpi.target); }

  formatValue(kpi: CockpitKpi, value: number | null | undefined): string {
    const v = value ?? 0;
    if (kpi.unit === 'eur') {
      return new Intl.NumberFormat('fr-FR', { style: 'currency', currency: 'EUR', maximumFractionDigits: 0 }).format(v);
    }
    return new Intl.NumberFormat('fr-FR', { maximumFractionDigits: 0 }).format(v);
  }

  formatDelta(kpi: CockpitKpi): string {
    const t = kpiTrend(kpi);
    if (t.delta === 0) return 'stable';
    const sign = t.delta > 0 ? '+' : '−';
    const abs = this.formatValue(kpi, Math.abs(t.delta));
    return t.percent === null ? `${sign}${abs}` : `${sign}${abs} (${sign}${Math.abs(t.percent)} %)`;
  }

  /** Vrai si le suivi a commencé dans les 12 semaines : la courbe est à zéro avant. */
  recentlyTracked(kpi: CockpitKpi): boolean {
    if (!kpi.trackedSince) return false;
    const since = new Date(kpi.trackedSince);
    return (this.today.getTime() - since.getTime()) < 84 * 24 * 3600 * 1000;
  }

  editTarget(kpi: CockpitKpi): void {
    this.editingTargetKey = kpi.key;
    this.targetInput = kpi.target;
  }

  cancelTarget(): void {
    this.editingTargetKey = null;
    this.targetInput = null;
  }

  saveTarget(kpi: CockpitKpi, clear = false): void {
    const value = clear || this.targetInput === null || (this.targetInput as unknown) === '' ? null : Number(this.targetInput);
    if (value !== null && (isNaN(value) || value < 0)) {
      this.toast.error('La cible doit être un nombre positif.');
      return;
    }
    this.savingTarget = true;
    this.cockpit.setTarget(kpi.key, value).subscribe({
      next: () => {
        kpi.target = value;
        this.savingTarget = false;
        this.cancelTarget();
        this.toast.success(value === null ? 'Cible retirée' : 'Cible enregistrée');
      },
      error: () => {
        this.savingTarget = false;
        this.toast.error('La cible n\'a pas pu être enregistrée.');
      }
    });
  }

  // ── Fil ──
  setFeedCategory(key: string): void {
    this.feedCategory = key;
    this.loadFeed();
  }

  categoryLabel(key: string): string {
    return this.feedCategories.find(c => c.key === key)?.label ?? key;
  }

  ago(iso: string | null): string {
    if (!iso) return '';
    const minutes = Math.max(0, Math.round((Date.now() - new Date(iso).getTime()) / 60000));
    if (minutes < 60) return `il y a ${minutes} min`;
    const hours = Math.round(minutes / 60);
    if (hours < 48) return `il y a ${hours} h`;
    return `il y a ${Math.round(hours / 24)} j`;
  }

  // ── RAZ ──
  openResetConfirm(): void {
    this.showResetConfirm = true;
    this.resetSuccess = false;
    this.resetError = '';
    this.resetPassword = '';
  }

  cancelReset(): void {
    this.showResetConfirm = false;
    this.resetPassword = '';
  }

  confirmReset(): void {
    if (!this.resetPassword) {
      this.resetError = 'Veuillez saisir le mot de passe de confirmation.';
      return;
    }
    this.resetLoading = true;
    this.resetError = '';
    this.adminService.resetDatabase(this.resetPassword).subscribe({
      next: () => {
        this.resetLoading = false;
        this.showResetConfirm = false;
        this.resetPassword = '';
        this.resetSuccess = true;
        setTimeout(() => {
          this.resetSuccess = false;
          this.refreshAll();
        }, 3000);
      },
      error: (err: any) => {
        this.resetLoading = false;
        this.resetError = err?.error?.message || 'Erreur lors de la réinitialisation.';
      }
    });
  }
}
