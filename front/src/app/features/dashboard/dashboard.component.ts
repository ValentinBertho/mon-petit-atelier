import { Component, inject, OnInit, OnDestroy, HostListener } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { RouterLink, Router } from '@angular/router';
import { AttentionItem, DashboardService, DayOverview, DayOverviewAppointment, DayOverviewRepairOrder } from '../../core/services/dashboard.service';
import { AuthService } from '../../core/services/auth.service';
import { GarageService } from '../../core/services/garage.service';
import { ModuleService } from '../../core/services/module.service';
import { VehicleService } from '../../core/services/vehicle.service';
import { AppointmentService } from '../../core/services/appointment.service';
import { DashboardStats } from '../../core/models/dashboard.model';
import { AuthResponse } from '../../core/models/user.model';
import { StatusLabelPipe } from '../../shared/pipes/status-label.pipe';
import { SpinnerComponent, EmptyStateComponent, BadgeComponent } from '../../shared/components';
import { Subject } from 'rxjs';
import { takeUntil } from 'rxjs/operators';
import { vehicleIdentifier } from '../../core/models/bike-types';
import { ToastService } from '../../shared/components/toast/toast.service';

@Component({
  selector: 'app-dashboard',
  standalone: true,
  imports: [CommonModule, FormsModule, RouterLink, SpinnerComponent, EmptyStateComponent, BadgeComponent],
  templateUrl: './dashboard.component.html',
  styleUrl: './dashboard.component.scss'
})
export class DashboardComponent implements OnInit, OnDestroy {
  private dashboardService = inject(DashboardService);
  private statusLabelPipe = new StatusLabelPipe();
  private authService = inject(AuthService);
  /** Atelier vélo : l'accueil rapide cherche par n° de série, marque ou nom du client. */
  readonly isBikeWorkshop = this.authService.isBikeWorkshop();
  private garageService = inject(GarageService);
  moduleService = inject(ModuleService);
  private appointmentService = inject(AppointmentService);
  private vehicleService = inject(VehicleService);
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

  // Accueil rapide
  quickOROpen = false;
  quickPlate = '';
  quickSearching = false;
  quickResult: { clientId: string; vehicleId: string; clientName: string; vehicleLabel: string; appointment?: DayOverviewAppointment } | null = null;
  quickNotFound = false;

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
    if (item.targetType === 'SETTINGS') return ['/settings/garage'];
    const base = { REPAIR_ORDER: '/repair-orders', QUOTE: '/quotes', INVOICE: '/invoices', APPOINTMENT: '/appointments' }[item.targetType];
    return [base, item.targetId];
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

  // ── Accueil rapide ───────────────────────────────────────────────────────

  openQuickOR(): void {
    this.quickOROpen = true;
    this.quickPlate = '';
    this.quickResult = null;
    this.quickNotFound = false;
    this.quickSearching = false;
  }

  closeQuickOR(): void {
    this.quickOROpen = false;
  }

  @HostListener('document:keydown.escape')
  onEscape(): void {
    if (this.quickOROpen) this.quickOROpen = false;
  }

  searchByPlate(): void {
    const plate = this.quickPlate.trim().toUpperCase().replace(/[^A-Z0-9]/g, '');
    if (!plate) return;
    const garageId = this.authService.getGarageId();
    if (!garageId) return;
    this.quickSearching = true;
    this.quickResult = null;
    this.quickNotFound = false;
    const search$ = this.isBikeWorkshop
      ? this.vehicleService.searchVehicles(garageId, this.quickPlate.trim())
      : this.vehicleService.searchByPlate(garageId, plate);
    search$.pipe(takeUntil(this.destroy$)).subscribe({
      next: (vehicles) => {
        this.quickSearching = false;
        if (vehicles.length > 0) {
          const v = vehicles[0];
          this.quickResult = {
            clientId: v.clientId,
            vehicleId: v.id,
            clientName: v.clientFullName ?? 'Client',
            vehicleLabel: [vehicleIdentifier(v), v.brand, v.model].filter(Boolean).join(' — '),
            appointment: this.todayAppointmentFor(v.id)
          };
        } else {
          this.quickNotFound = true;
        }
      },
      error: () => { this.quickSearching = false; this.quickNotFound = true; }
    });
  }

  /** RDV du jour encore ouvert pour ce véhicule : l'OR créé à l'accueil lui sera rattaché. */
  private todayAppointmentFor(vehicleId: string): DayOverviewAppointment | undefined {
    return this.dayOverview?.appointments?.find(a =>
      a.vehicleId === vehicleId && ['PENDING', 'CONFIRMED', 'IN_PROGRESS'].includes(a.status));
  }

  navigateToNewOR(clientId?: string, vehicleId?: string): void {
    const params: any = {};
    if (clientId) params['clientId'] = clientId;
    if (vehicleId) params['vehicleId'] = vehicleId;
    const appointment = this.quickResult?.appointment;
    if (clientId && appointment) {
      params['appointmentId'] = appointment.id;
      if (appointment.serviceName) params['description'] = appointment.serviceName;
    }
    // Plaque inconnue : on la reprend dans le formulaire, avec un nouveau client.
    if (!clientId && this.quickPlate.trim()) params['plate'] = this.quickPlate.trim().toUpperCase();
    this.quickOROpen = false;
    this.router.navigate(['/repair-orders/new'], { queryParams: params });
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
    return new Date().toLocaleDateString('fr-FR', { weekday: 'long', day: 'numeric', month: 'long', year: 'numeric' });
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
