import { Component, inject, OnInit } from '@angular/core';
import { CommonModule } from '@angular/common';
import { RouterLink, Router } from '@angular/router';
import { DashboardService } from '../../core/services/dashboard.service';
import { AuthService } from '../../core/services/auth.service';
import { GarageService } from '../../core/services/garage.service';
import { DashboardStats } from '../../core/models/dashboard.model';
import { ReminderItem, ReminderService } from '../../core/services/reminder.service';
import {
  CardComponent,
  StatCardComponent,
  SpinnerComponent,
  EmptyStateComponent,
  BadgeComponent
} from '../../shared/components';

@Component({
  selector: 'app-dashboard',
  standalone: true,
  imports: [
    CommonModule,
    RouterLink,
    CardComponent,
    StatCardComponent,
    SpinnerComponent,
    EmptyStateComponent,
    BadgeComponent
  ],
  templateUrl: './dashboard.component.html',
  styleUrl: './dashboard.component.scss'
})
export class DashboardComponent implements OnInit {
  private dashboardService = inject(DashboardService);
  private authService = inject(AuthService);
  private garageService = inject(GarageService);
  private reminderService = inject(ReminderService);
  private router = inject(Router);

  stats: DashboardStats | null = null;
  loading = true;
  error = '';
  reminders: ReminderItem[] = [];
  sendingReminders = false;

  ngOnInit(): void {
    const garageId = this.authService.getGarageId();
    if (garageId) {
      this.garageService.getGarage(garageId).subscribe({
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
    this.dashboardService.getDashboardStats(garageId).subscribe({
      next: (data) => {
        this.stats = data;
        this.loading = false;
        this.loadReminderPreview();
      },
      error: () => {
        this.error = 'Impossible de charger le tableau de bord';
        this.loading = false;
      }
    });
  }

  formatTime(dateStr: string): string {
    const d = new Date(dateStr);
    return d.toLocaleTimeString('fr-FR', { hour: '2-digit', minute: '2-digit' });
  }

  formatDate(dateStr: string): string {
    const d = new Date(dateStr);
    return d.toLocaleDateString('fr-FR', { weekday: 'short', day: 'numeric', month: 'short' });
  }



  loadReminderPreview(): void {
    const garageId = this.authService.getGarageId();
    if (!garageId) return;
    this.reminderService.preview(garageId).subscribe({
      next: (items) => this.reminders = items.slice(0, 6),
      error: () => this.reminders = []
    });
  }

  dispatchReminders(): void {
    const garageId = this.authService.getGarageId();
    if (!garageId) return;
    this.sendingReminders = true;
    this.reminderService.dispatch(garageId).subscribe({
      next: () => {
        this.sendingReminders = false;
        this.loadReminderPreview();
      },
      error: () => this.sendingReminders = false
    });
  }

  getTodayFormatted(): string {
    return new Date().toLocaleDateString('fr-FR', {
      weekday: 'long',
      day: 'numeric',
      month: 'long',
      year: 'numeric'
    });
  }

  getStatusLabel(status: string): string {
    const labels: Record<string, string> = {
      'PENDING': 'En attente',
      'CONFIRMED': 'Confirme',
      'IN_PROGRESS': 'En cours',
      'COMPLETED': 'Termine',
      'CANCELLED': 'Annule'
    };
    return labels[status] || status;
  }
}
