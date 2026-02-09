import { Component, inject, OnInit } from '@angular/core';
import { CommonModule } from '@angular/common';
import { RouterLink } from '@angular/router';
import { AppointmentService } from '../../../core/services/appointment.service';
import { AuthService } from '../../../core/services/auth.service';
import { Appointment } from '../../../core/models/appointment.model';

@Component({
  selector: 'app-appointment-calendar',
  standalone: true,
  imports: [CommonModule, RouterLink],
  templateUrl: './appointment-calendar.component.html',
  styleUrl: './appointment-calendar.component.scss'
})
export class AppointmentCalendarComponent implements OnInit {
  private appointmentService = inject(AppointmentService);
  private authService = inject(AuthService);

  currentWeekStart = this.getMonday(new Date());
  appointments: Appointment[] = [];
  loading = true;
  selectedAppointment: Appointment | null = null;
  weekDays: Date[] = [];

  ngOnInit(): void {
    this.buildWeekDays();
    this.loadAppointments();
  }

  private getMonday(d: Date): Date {
    const date = new Date(d);
    const day = date.getDay();
    const diff = date.getDate() - day + (day === 0 ? -6 : 1);
    date.setDate(diff);
    date.setHours(0, 0, 0, 0);
    return date;
  }

  buildWeekDays(): void {
    this.weekDays = [];
    for (let i = 0; i < 7; i++) {
      const d = new Date(this.currentWeekStart);
      d.setDate(d.getDate() + i);
      this.weekDays.push(d);
    }
  }

  loadAppointments(): void {
    const garageId = this.authService.getGarageId();
    if (!garageId) return;
    this.loading = true;
    const weekStart = this.formatDate(this.currentWeekStart);
    this.appointmentService.getWeekAppointments(garageId, weekStart).subscribe({
      next: (data) => {
        this.appointments = data;
        this.loading = false;
      },
      error: () => { this.loading = false; }
    });
  }

  prevWeek(): void {
    this.currentWeekStart = new Date(this.currentWeekStart.getTime() - 7 * 86400000);
    this.buildWeekDays();
    this.loadAppointments();
  }

  nextWeek(): void {
    this.currentWeekStart = new Date(this.currentWeekStart.getTime() + 7 * 86400000);
    this.buildWeekDays();
    this.loadAppointments();
  }

  goToToday(): void {
    this.currentWeekStart = this.getMonday(new Date());
    this.buildWeekDays();
    this.loadAppointments();
  }

  getAppointmentsForDay(day: Date): Appointment[] {
    const dayStr = this.formatDate(day);
    return this.appointments.filter(a => a.startTime?.startsWith(dayStr))
      .sort((a, b) => a.startTime.localeCompare(b.startTime));
  }

  selectAppointment(a: Appointment): void {
    this.selectedAppointment = this.selectedAppointment?.id === a.id ? null : a;
  }

  closeDetail(): void {
    this.selectedAppointment = null;
  }

  updateStatus(id: string, action: string): void {
    const garageId = this.authService.getGarageId();
    if (!garageId) return;
    let obs;
    switch (action) {
      case 'confirm': obs = this.appointmentService.confirmAppointment(garageId, id); break;
      case 'start': obs = this.appointmentService.startAppointment(garageId, id); break;
      case 'complete': obs = this.appointmentService.completeAppointment(garageId, id); break;
      case 'cancel': obs = this.appointmentService.cancelAppointment(garageId, id); break;
      default: return;
    }
    obs.subscribe({
      next: () => {
        this.selectedAppointment = null;
        this.loadAppointments();
      }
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

  getAvailableActions(status: string): { action: string; label: string; btnClass: string }[] {
    switch (status) {
      case 'PENDING':
        return [
          { action: 'confirm', label: 'Confirmer', btnClass: 'btn btn-sm btn-primary' },
          { action: 'cancel', label: 'Annuler', btnClass: 'btn btn-sm btn-danger' }
        ];
      case 'CONFIRMED':
        return [
          { action: 'start', label: 'Demarrer', btnClass: 'btn btn-sm btn-primary' },
          { action: 'cancel', label: 'Annuler', btnClass: 'btn btn-sm btn-danger' }
        ];
      case 'IN_PROGRESS':
        return [
          { action: 'complete', label: 'Terminer', btnClass: 'btn btn-sm btn-success' }
        ];
      default:
        return [];
    }
  }

  formatDate(d: Date): string {
    return d.toISOString().split('T')[0];
  }

  formatTime(dateStr: string): string {
    return new Date(dateStr).toLocaleTimeString('fr-FR', { hour: '2-digit', minute: '2-digit' });
  }

  formatDateTime(dateStr: string): string {
    return new Date(dateStr).toLocaleDateString('fr-FR', {
      day: 'numeric',
      month: 'long',
      year: 'numeric',
      hour: '2-digit',
      minute: '2-digit'
    });
  }

  formatDayName(d: Date): string {
    return d.toLocaleDateString('fr-FR', { weekday: 'short' });
  }

  formatDayNumber(d: Date): string {
    return d.getDate().toString();
  }

  formatMonthLabel(d: Date): string {
    return d.toLocaleDateString('fr-FR', { month: 'short' });
  }

  formatWeekRange(): string {
    const end = new Date(this.currentWeekStart);
    end.setDate(end.getDate() + 6);
    const opts: Intl.DateTimeFormatOptions = { day: 'numeric', month: 'long' };
    return `${this.currentWeekStart.toLocaleDateString('fr-FR', opts)} - ${end.toLocaleDateString('fr-FR', { ...opts, year: 'numeric' })}`;
  }

  isToday(d: Date): boolean {
    const today = new Date();
    return d.getDate() === today.getDate() && d.getMonth() === today.getMonth() && d.getFullYear() === today.getFullYear();
  }
}
