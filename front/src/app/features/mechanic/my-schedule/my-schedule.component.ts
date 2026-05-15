import { Component, OnInit, inject } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { AppointmentService } from '../../../core/services/appointment.service';
import { AuthService } from '../../../core/services/auth.service';
import { Appointment } from '../../../core/models/appointment.model';
import { SpinnerComponent } from '../../../shared/components/spinner/spinner.component';
import { BadgeComponent } from '../../../shared/components/badge/badge.component';

@Component({
  selector: 'app-my-schedule',
  standalone: true,
  imports: [CommonModule, FormsModule, RouterLink, SpinnerComponent, BadgeComponent],
  templateUrl: './my-schedule.component.html',
  styleUrl: './my-schedule.component.scss'
})
export class MyScheduleComponent implements OnInit {
  private appointmentService = inject(AppointmentService);
  private authService = inject(AuthService);

  selectedDate = this.todayLocalDate();
  appointments: Appointment[] = [];
  loading = true;

  get currentUser() {
    return this.authService.getCurrentUser();
  }

  ngOnInit(): void {
    this.loadAppointments();
  }

  loadAppointments(): void {
    const garageId = this.authService.getGarageId();
    const user = this.authService.getCurrentUser();
    if (!garageId || !user) {
      this.loading = false;
      return;
    }

    const fullName = `${user.firstName} ${user.lastName}`.trim().toLowerCase();

    this.loading = true;
    this.appointmentService.getAppointments(garageId, this.selectedDate).subscribe({
      next: (appointments) => {
        this.appointments = (appointments || [])
          .filter(apt => (apt.mechanicFullName || '').trim().toLowerCase() === fullName)
          .sort((a, b) => a.startTime.localeCompare(b.startTime));
        this.loading = false;
      },
      error: () => this.loading = false
    });
  }

  prevDay(): void {
    const d = new Date(this.selectedDate + 'T12:00:00');
    d.setDate(d.getDate() - 1);
    this.selectedDate = d.toISOString().split('T')[0];
    this.loadAppointments();
  }

  nextDay(): void {
    const d = new Date(this.selectedDate + 'T12:00:00');
    d.setDate(d.getDate() + 1);
    this.selectedDate = d.toISOString().split('T')[0];
    this.loadAppointments();
  }

  goToToday(): void {
    this.selectedDate = this.todayLocalDate();
    this.loadAppointments();
  }

  isToday(): boolean {
    return this.selectedDate === this.todayLocalDate();
  }

  private todayLocalDate(): string {
    const d = new Date();
    return `${d.getFullYear()}-${String(d.getMonth()+1).padStart(2,'0')}-${String(d.getDate()).padStart(2,'0')}`;
  }

  formatDateLabel(): string {
    const date = new Date(this.selectedDate + 'T12:00:00');
    return date.toLocaleDateString('fr-FR', {
      weekday: 'long',
      day: 'numeric',
      month: 'long',
      year: 'numeric'
    });
  }

  getDayName(): string {
    const date = new Date(this.selectedDate + 'T12:00:00');
    return date.toLocaleDateString('fr-FR', { weekday: 'short' }).toUpperCase();
  }

  getDayNumber(): number {
    return new Date(this.selectedDate + 'T12:00:00').getDate();
  }

  getMonthLabel(): string {
    const date = new Date(this.selectedDate + 'T12:00:00');
    return date.toLocaleDateString('fr-FR', { month: 'short' }).toUpperCase();
  }

  getStatusLabel(status: string): string {
    const map: Record<string, string> = {
      'PENDING': 'En attente',
      'CONFIRMED': 'Confirmé',
      'IN_PROGRESS': 'En cours',
      'COMPLETED': 'Terminé',
      'CANCELLED': 'Annulé',
    };
    return map[status] || status;
  }

  formatTime(dateStr: string): string {
    if (!dateStr) return '';
    try {
      const date = dateStr.includes('T') ? new Date(dateStr) : new Date('2000-01-01T' + dateStr);
      return date.toLocaleTimeString('fr-FR', { hour: '2-digit', minute: '2-digit' });
    } catch {
      return dateStr;
    }
  }
}
