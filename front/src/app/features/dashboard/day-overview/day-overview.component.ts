import { Component, OnInit, inject } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { DashboardService, DayOverview, DayOverviewAppointment, DayOverviewRepairOrder, CashClosing } from '../../../core/services/dashboard.service';
import { AuthService } from '../../../core/services/auth.service';
import { BadgeComponent } from '../../../shared/components/badge/badge.component';
import { SpinnerComponent } from '../../../shared/components/spinner/spinner.component';

@Component({
  selector: 'app-day-overview',
  standalone: true,
  imports: [CommonModule, FormsModule, RouterLink, BadgeComponent, SpinnerComponent],
  templateUrl: './day-overview.component.html',
  styleUrl: './day-overview.component.scss'
})
export class DayOverviewComponent implements OnInit {
  private dashboardService = inject(DashboardService);
  private authService = inject(AuthService);

  overview: DayOverview | null = null;
  cashClosing: CashClosing | null = null;
  loading = false;
  selectedDate: string = new Date().toISOString().slice(0, 10);

  readonly aptStatusLabels: Record<string, string> = {
    PENDING: 'En attente', CONFIRMED: 'Confirmé', IN_PROGRESS: 'En cours',
    COMPLETED: 'Terminé', CANCELLED: 'Annulé'
  };

  readonly orStatusLabels: Record<string, string> = {
    DRAFT: 'Brouillon', IN_PROGRESS: 'En cours', WAITING_PARTS: 'Attente pièces',
    COMPLETED: 'Terminé', INVOICED: 'Facturé', CANCELLED: 'Annulé'
  };

  ngOnInit(): void {
    this.load();
  }

  load(): void {
    const garageId = this.authService.getGarageId();
    if (!garageId) return;
    this.loading = true;
    this.dashboardService.getDayOverview(garageId, this.selectedDate).subscribe({
      next: (data) => { this.overview = data; this.loading = false; },
      error: () => this.loading = false
    });
    // Récap caisse réservé au propriétaire (l'API refuse le mécanicien).
    if (!this.authService.isGarageOwner()) return;
    this.dashboardService.getCashClosing(garageId, this.selectedDate).subscribe({
      next: (data) => this.cashClosing = data,
      error: () => this.cashClosing = null
    });
  }

  formatTime(dt: string): string {
    return new Date(dt).toLocaleTimeString('fr-FR', { hour: '2-digit', minute: '2-digit' });
  }

  getDateLabel(): string {
    const d = new Date(this.selectedDate + 'T12:00:00');
    return d.toLocaleDateString('fr-FR', { weekday: 'long', day: 'numeric', month: 'long', year: 'numeric' });
  }

  goToToday(): void {
    this.selectedDate = new Date().toISOString().slice(0, 10);
    this.load();
  }

  isToday(): boolean {
    return this.selectedDate === new Date().toISOString().slice(0, 10);
  }
}
