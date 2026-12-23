import { Component, inject, OnInit, OnDestroy } from '@angular/core';
import { CommonModule } from '@angular/common';
import { RouterLink, Router } from '@angular/router';
import { AttentionItem, DashboardService, DayOverview, DayOverviewAppointment, DayOverviewRepairOrder } from '../../core/services/dashboard.service';
import { AuthService } from '../../core/services/auth.service';
import { GarageService } from '../../core/services/garage.service';
import { ModuleService } from '../../core/services/module.service';
import { AppointmentService } from '../../core/services/appointment.service';
import { DashboardStats } from '../../core/models/dashboard.model';
import { AuthResponse } from '../../core/models/user.model';
import { StatusLabelPipe } from '../../shared/pipes/status-label.pipe';
import { SpinnerComponent, EmptyStateComponent, BadgeComponent } from '../../shared/components';
import { Subject } from 'rxjs';
import { takeUntil } from 'rxjs/operators';
import { CounterIntakeComponent } from './counter-intake/counter-intake.component';
import { ToastService } from '../../shared/components/toast/toast.service';

@Component({
  selector: 'app-dashboard',
  standalone: true,
  imports: [CommonModule, CounterIntakeComponent, RouterLink, SpinnerComponent, EmptyStateComponent, BadgeComponent],
  templateUrl: './dashboard.component.html',
  styleUrl: './dashboard.component.scss'
})
export class DashboardComponent implements OnInit, OnDestroy {
  private dashboardService = inject(DashboardService);
  private statusLabelPipe = new StatusLabelPipe();
  private authService = inject(AuthService);
  /** Atelier vélo : les guides s'ouvrent dans leur version vélo. */
  readonly isBikeWorkshop = this.authService.isBikeWorkshop();
  private garageService = inject(GarageService);
  moduleService = inject(ModuleService);
  private appointmentService = inject(AppointmentService);
  private router = inject(Router);
  private toastService = inject(ToastService);

  private readonly destroy$ = new Subject<void>();

  stats: DashboardStats | null = null;
  dayOverview: DayOverview | null = null;
  attentionItems: AttentionItem[] = [];
  attentionExpanded = false;
  readonly attentionPreview = 5;
  loading = true;
  error = '';
  currentUser: AuthResponse | null = null;

  /** « Accueil rapide » ouvert : quatre champs, puis devis ou réparation. */
  counterOpen = false;

  ngOnDestroy(): void {
    this.destroy$.next();
    this.destroy$.complete();
  }

  ngOnInit(): void {
    this.currentUser = this.authService.getCurrentUser();
    const garageId = this.authService.getGarageId();
    if (garageId) {
      this.garageService.getGarage(garageId).pipe(takeUntil(this.destroy$)).subscribe({
        next: (garage) => {
          if (!garage.onboardingCompleted) {
            this.router.navigate(['/onboarding']);
          } else {
            this.loadDashboard();
          }
        },
        error: () => this.loadDashboard()
      });
    } else {
      this.loadDashboard();
    }
  }

  loadDashboard(): void {
    const garageId = this.authService.getGarageId();
    if (!garageId) return;
    this.loading = true;
    this.dashboardService.getDashboardStats(garageId).pipe(takeUntil(this.destroy$)).subscribe({
      next: (data) => {
        this.stats = data;
        this.loading = false;
        this.loadDayOverview();
        this.loadAttention();
      },
      error: () => {
        this.error = 'Impossible de charger le tableau de bord';
        this.loading = false;
      }
    });
  }

  loadDayOverview(): void {
    const garageId = this.authService.getGarageId();
    if (!garageId) return;
    this.dashboardService.getDayOverview(garageId).pipe(takeUntil(this.destroy$)).subscribe({
      next: (data) => this.dayOverview = data,
      error: () => {}
    });
  }



  loadAttention(): void {
    const garageId = this.authService.getGarageId();
    if (!garageId) return;
    this.dashboardService.getAttention(garageId).pipe(takeUntil(this.destroy$)).subscribe({
      next: (items) => this.attentionItems = items,
      error: () => {}
    });
  }

  get visibleAttentionItems(): AttentionItem[] {
    return this.attentionExpanded ? this.attentionItems : this.attentionItems.slice(0, this.attentionPreview);
  }

  get urgentAttentionCount(): number {
    return this.attentionItems.filter(item => item.severity === 'HIGH').length;
  }

  attentionBusyId: string | null = null;

  /** Action directe dans la ligne, pour éviter d'ouvrir la fiche : confirmer un RDV, facturer un OR ou un RDV. */
  attentionAction(item: AttentionItem): string | null {
    if (item.type === 'APPOINTMENT_TO_CONFIRM') return 'Confirmer';
    if (['TO_INVOICE', 'APPOINTMENT_TO_INVOICE'].includes(item.type) && this.authService.isGarageOwner()) return 'Facturer';
    return null;
  }

  runAttentionAction(item: AttentionItem): void {
    if (item.type === 'TO_INVOICE') {
      this.router.navigate(['/repair-orders', item.targetId], { queryParams: { facturer: 1 } });
      return;
    }
    if (item.type === 'APPOINTMENT_TO_INVOICE') {
      this.router.navigate(['/appointments', item.targetId], { queryParams: { facturer: 1 } });
      return;
    }
    const garageId = this.authService.getGarageId();
    if (!garageId) return;
    this.attentionBusyId = item.targetId;
    this.appointmentService.confirmAppointment(garageId, item.targetId).pipe(takeUntil(this.destroy$)).subscribe({
      next: () => {
        this.attentionBusyId = null;
        this.toastService.success('Rendez-vous confirmé. Le client est prévenu s\'il a une adresse e-mail.');
        this.loadAttention();
        this.loadDayOverview();
      },
      error: (err) => {
        this.attentionBusyId = null;
        this.toastService.error(err?.error?.message || 'Le rendez-vous n\'a pas pu être confirmé.');
      }
    });
  }

  attentionLink(item: AttentionItem): string[] {
    if (item.targetType === 'SETTINGS' || item.targetType === 'CASH_ARCHIVE') return ['/settings/garage'];
    const base = { REPAIR_ORDER: '/repair-orders', QUOTE: '/quotes', INVOICE: '/invoices', APPOINTMENT: '/appointments' }[item.targetType];
    return [base, item.targetId];
  }

  // ── Tableau de l'atelier ─────────────────────────────────────────────────
  /** À l'accueil : clients attendus aujourd'hui, pas encore pris en charge. */
  get atDeskAppointments(): DayOverviewAppointment[] {
    return this.todayAppointments
      .filter(a => ['PENDING', 'CONFIRMED'].includes(a.status))
      .sort((a, b) => new Date(a.startTime).getTime() - new Date(b.startTime).getTime());
  }
  get draftOrders(): DayOverviewRepairOrder[] {
    return this.workshopOrders.filter(or => ['DRAFT', 'OPEN'].includes(or.status));
  }
  get atDeskCount(): number { return this.atDeskAppointments.length + this.draftOrders.length; }
  /** Sur le pont : réparations commencées, y compris celles qui attendent une pièce. */
  get onLiftOrders(): DayOverviewRepairOrder[] {
    return this.workshopOrders.filter(or => ['IN_PROGRESS', 'WAITING_PARTS'].includes(or.status));
  }
  get onLiftCount(): number {
    return (this.dayOverview?.activeRepairOrders ?? []).filter(or => or.status === 'IN_PROGRESS').length;
  }
  get readyOrders(): DayOverviewRepairOrder[] { return this.dayOverview?.readyRepairOrders ?? []; }
  get myWorkshopOnly(): boolean { return this.myWorkshopOrders.length > 0; }
  get boardIsEmpty(): boolean {
    return this.atDeskCount === 0 && this.onLiftOrders.length === 0
      && this.inProgressAppointments.length === 0 && this.readyOrders.length === 0;
  }

  // ── KPI getters ──────────────────────────────────────────────────────────

  get activeORsCount(): number {
    return this.dayOverview?.activeRepairOrders?.filter(or => ['IN_PROGRESS', 'OPEN'].includes(or.status)).length ?? 0;
  }

  get waitingPartsCount(): number {
    return this.dayOverview?.activeRepairOrders?.filter(or => or.status === 'WAITING_PARTS').length ?? 0;
  }

  get waitingPartsORs(): DayOverviewRepairOrder[] {
    return this.dayOverview?.activeRepairOrders?.filter(or => or.status === 'WAITING_PARTS') ?? [];
  }

  get todayAppointments(): DayOverviewAppointment[] {
    return this.dayOverview?.appointments?.filter(a => a.status !== 'CANCELLED') ?? [];
  }

  get nextAppointment(): DayOverviewAppointment | null {
    const now = new Date();
    const upcoming = this.todayAppointments
      .filter(a => ['PENDING', 'CONFIRMED'].includes(a.status) && new Date(a.startTime) >= now)
      .sort((a, b) => new Date(a.startTime).getTime() - new Date(b.startTime).getTime());
    return upcoming[0] ?? null;
  }

  // ── In-progress appointments ─────────────────────────────────────────────

  get inProgressAppointments(): DayOverviewAppointment[] {
    return this.dayOverview?.appointments?.filter(a => a.status === 'IN_PROGRESS') || [];
  }

  terminateAppointment(id: string): void {
    const garageId = this.authService.getGarageId();
    if (!garageId) return;
    this.appointmentService.completeAppointment(garageId, id).pipe(takeUntil(this.destroy$)).subscribe({
      next: () => this.loadDayOverview(),
      error: () => {}
    });
  }

  // ── Helpers ──────────────────────────────────────────────────────────────

  getTodayFormatted(): string {
    const text = new Date().toLocaleDateString('fr-FR', { weekday: 'long', day: 'numeric', month: 'long', year: 'numeric' });
    return text.charAt(0).toUpperCase() + text.slice(1);
  }

  getUserFirstName(): string { return this.currentUser?.firstName ?? ''; }

  getInitials(name: string): string {
    if (!name?.trim()) return '?';
    const parts = name.trim().split(/\s+/);
    return parts.length >= 2
      ? (parts[0][0] + parts[parts.length - 1][0]).toUpperCase()
      : name.substring(0, 2).toUpperCase();
  }

  formatTime(dateStr: string): string {
    return new Date(dateStr).toLocaleTimeString('fr-FR', { hour: '2-digit', minute: '2-digit' });
  }

  formatDate(dateStr: string): string {
    return new Date(dateStr).toLocaleDateString('fr-FR', { weekday: 'short', day: 'numeric', month: 'short' });
  }

  getDuration(startStr: string, endStr: string): string {
    const diff = Math.round((new Date(endStr).getTime() - new Date(startStr).getTime()) / 60000);
    if (diff <= 0) return '';
    if (diff < 60) return `${diff} min`;
    const h = Math.floor(diff / 60);
    const m = diff % 60;
    return m > 0 ? `${h}h${m.toString().padStart(2, '0')}` : `${h}h`;
  }

  getApptColor(id: string): string {
    const palette = ['#E8531A', '#2F5D86', '#C97A0F', '#6B3A6B', '#2D6A4F', '#4A3F36'];
    let h = 0;
    for (let i = 0; i < id.length; i++) h = ((h << 5) - h + id.charCodeAt(i)) | 0;
    return palette[Math.abs(h) % palette.length];
  }

  getStatusLabel(status: string): string {
    return this.statusLabelPipe.transform(status);
  }

  getRepairStep(status: string): string {
    return this.statusLabelPipe.transform(status);
  }

  getRepairProgress(status: string): number {
    const map: Record<string, number> = {
      'DRAFT': 0, 'OPEN': 8, 'IN_PROGRESS': 62, 'WAITING_PARTS': 35, 'COMPLETED': 100, 'CANCELLED': 0,
    };
    return map[status] ?? 0;
  }

  /** Le mécanicien voit d'abord ses OR ; s'il n'en a aucun, ceux de l'atelier. */
  private get myWorkshopOrders(): DayOverviewRepairOrder[] {
    const userId = this.currentUser?.userId;
    if (this.currentUser?.role !== 'MECHANIC' || !userId) return [];
    return (this.dayOverview?.activeRepairOrders ?? []).filter(or => or.mechanicId === userId);
  }

  get workshopOrders(): DayOverviewRepairOrder[] {
    const mine = this.myWorkshopOrders;
    return mine.length > 0 ? mine : (this.dayOverview?.activeRepairOrders ?? []);
  }

  get workshopTitle(): string {
    return this.myWorkshopOrders.length > 0 ? 'Mes OR en cours' : 'OR en atelier';
  }

  isWaiting(status: string): boolean { return status === 'WAITING_PARTS'; }

  formatCurrency(amount: number): string {
    return new Intl.NumberFormat('fr-FR', { style: 'currency', currency: 'EUR', maximumFractionDigits: 0 }).format(amount ?? 0);
  }
}
