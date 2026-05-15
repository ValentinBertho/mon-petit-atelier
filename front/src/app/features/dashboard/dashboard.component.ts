import { Component, inject, OnInit, OnDestroy } from '@angular/core';
import { CommonModule } from '@angular/common';
import { RouterLink, Router } from '@angular/router';
import { DashboardService, DayOverview, DayOverviewAppointment } from '../../core/services/dashboard.service';
import { AuthService } from '../../core/services/auth.service';
import { GarageService } from '../../core/services/garage.service';
import { AppointmentService } from '../../core/services/appointment.service';
import { DashboardStats } from '../../core/models/dashboard.model';
import { AuthResponse } from '../../core/models/user.model';
import { ReminderItem, ReminderService } from '../../core/services/reminder.service';
import {
  SpinnerComponent,
  EmptyStateComponent,
  BadgeComponent,
  SparklineComponent,
} from '../../shared/components';
import { Subject } from 'rxjs';
import { takeUntil } from 'rxjs/operators';

@Component({
  selector: 'app-dashboard',
  standalone: true,
  imports: [
    CommonModule,
    RouterLink,
    SpinnerComponent,
    EmptyStateComponent,
    BadgeComponent,
    SparklineComponent,
  ],
  templateUrl: './dashboard.component.html',
  styleUrl: './dashboard.component.scss'
})
export class DashboardComponent implements OnInit, OnDestroy {
  private dashboardService = inject(DashboardService);
  private authService = inject(AuthService);
  private garageService = inject(GarageService);
  private reminderService = inject(ReminderService);
  private appointmentService = inject(AppointmentService);
  private router = inject(Router);

  private readonly destroy$ = new Subject<void>();

  stats: DashboardStats | null = null;
  dayOverview: DayOverview | null = null;
  loading = true;
  error = '';
  currentUser: AuthResponse | null = null;
  reminders: ReminderItem[] = [];
  sendingReminders = false;

  // Placeholder sparkline data until backend exposes weekly revenue endpoint
  weeklySparkData = [28, 32, 24, 40, 36, 44, 42, 52, 48, 60];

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
        this.loadReminderPreview();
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

  loadReminderPreview(): void {
    const garageId = this.authService.getGarageId();
    if (!garageId) return;
    this.reminderService.preview(garageId).pipe(takeUntil(this.destroy$)).subscribe({
      next: (items) => this.reminders = items.slice(0, 6),
      error: () => this.reminders = []
    });
  }

  dispatchReminders(): void {
    const garageId = this.authService.getGarageId();
    if (!garageId) return;
    this.sendingReminders = true;
    this.reminderService.dispatch(garageId).pipe(takeUntil(this.destroy$)).subscribe({
      next: () => {
        this.sendingReminders = false;
        this.loadReminderPreview();
      },
      error: () => this.sendingReminders = false
    });
  }

  // ── Date helpers ────────────────────────────────────────────────────

  getDayNumber(): string {
    return new Date().getDate().toString();
  }

  getMonthLabel(): string {
    const d = new Date();
    return d.toLocaleDateString('fr-FR', { month: 'long' }) + ' ' + d.getFullYear();
  }

  getWeekDayLabel(): string {
    return new Date().toLocaleDateString('fr-FR', { weekday: 'long' });
  }

  getWeekNumber(): number {
    const d = new Date();
    d.setHours(0, 0, 0, 0);
    d.setDate(d.getDate() + 3 - ((d.getDay() + 6) % 7));
    const week1 = new Date(d.getFullYear(), 0, 4);
    return 1 + Math.round(((d.getTime() - week1.getTime()) / 86400000 - 3 + ((week1.getDay() + 6) % 7)) / 7);
  }

  getTodayFormatted(): string {
    return new Date().toLocaleDateString('fr-FR', {
      weekday: 'long', day: 'numeric', month: 'long', year: 'numeric'
    });
  }

  // ── User helpers ─────────────────────────────────────────────────────

  getUserFirstName(): string {
    return this.currentUser?.firstName ?? '';
  }

  getUserInitials(): string {
    const u = this.currentUser;
    if (!u) return '?';
    return ((u.firstName?.[0] ?? '') + (u.lastName?.[0] ?? '')).toUpperCase() || '?';
  }

  getInitials(name: string): string {
    if (!name?.trim()) return '?';
    const parts = name.trim().split(/\s+/);
    return parts.length >= 2
      ? (parts[0][0] + parts[parts.length - 1][0]).toUpperCase()
      : name.substring(0, 2).toUpperCase();
  }

  // ── Appointment helpers ──────────────────────────────────────────────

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
    const labels: Record<string, string> = {
      'PENDING': 'En attente',
      'CONFIRMED': 'Confirmé',
      'IN_PROGRESS': 'En cours',
      'COMPLETED': 'Terminé',
      'CANCELLED': 'Annulé'
    };
    return labels[status] || status;
  }

  // ── Repair order helpers ─────────────────────────────────────────────

  getRepairStep(status: string): string {
    const map: Record<string, string> = {
      'OPEN': 'En attente',
      'IN_PROGRESS': 'En cours',
      'WAITING_PARTS': 'Pièce attendue',
      'COMPLETED': 'Terminé',
      'CANCELLED': 'Annulé',
    };
    return map[status] ?? status;
  }

  getRepairProgress(status: string): number {
    const map: Record<string, number> = {
      'OPEN': 8,
      'IN_PROGRESS': 62,
      'WAITING_PARTS': 35,
      'COMPLETED': 100,
      'CANCELLED': 0,
    };
    return map[status] ?? 50;
  }

  isWaiting(status: string): boolean {
    return status === 'WAITING_PARTS';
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

  // ── Finance helpers ─────────────────────────────────────────────────

  formatCurrency(amount: number): string {
    return new Intl.NumberFormat('fr-FR', {
      style: 'currency', currency: 'EUR', maximumFractionDigits: 0
    }).format(amount ?? 0);
  }
}
