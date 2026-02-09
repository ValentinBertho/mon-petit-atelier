import { Component, OnInit, inject } from '@angular/core';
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

  currentDate = new Date();
  viewMode: 'day' | 'week' = 'week';
  appointments: Appointment[] = [];
  loading = true;
  hours: number[] = [];
  weekDays: Date[] = [];

  ngOnInit(): void {
    this.hours = Array.from({ length: 12 }, (_, i) => i + 7); // 7h - 18h
    this.updateView();
  }

  updateView(): void {
    if (this.viewMode === 'week') {
      this.calculateWeekDays();
      this.loadWeekAppointments();
    } else {
      this.weekDays = [new Date(this.currentDate)];
      this.loadDayAppointments();
    }
  }

  private calculateWeekDays(): void {
    const startOfWeek = new Date(this.currentDate);
    const day = startOfWeek.getDay();
    const diff = day === 0 ? -6 : 1 - day; // Monday start
    startOfWeek.setDate(startOfWeek.getDate() + diff);

    this.weekDays = [];
    for (let i = 0; i < 7; i++) {
      const d = new Date(startOfWeek);
      d.setDate(d.getDate() + i);
      this.weekDays.push(d);
    }
  }

  private loadWeekAppointments(): void {
    const garageId = this.authService.getGarageId();
    if (!garageId) return;

    this.loading = true;
    const weekStart = this.formatDate(this.weekDays[0]);

    this.appointmentService.getWeekAppointments(garageId, weekStart).subscribe({
      next: (data) => {
        this.appointments = data;
        this.loading = false;
      },
      error: () => {
        this.loading = false;
      }
    });
  }

  private loadDayAppointments(): void {
    const garageId = this.authService.getGarageId();
    if (!garageId) return;

    this.loading = true;
    const dateStr = this.formatDate(this.currentDate);

    this.appointmentService.getAppointments(garageId, dateStr).subscribe({
      next: (data) => {
        this.appointments = data;
        this.loading = false;
      },
      error: () => {
        this.loading = false;
      }
    });
  }

  navigatePrev(): void {
    if (this.viewMode === 'week') {
      this.currentDate.setDate(this.currentDate.getDate() - 7);
    } else {
      this.currentDate.setDate(this.currentDate.getDate() - 1);
    }
    this.currentDate = new Date(this.currentDate);
    this.updateView();
  }

  navigateNext(): void {
    if (this.viewMode === 'week') {
      this.currentDate.setDate(this.currentDate.getDate() + 7);
    } else {
      this.currentDate.setDate(this.currentDate.getDate() + 1);
    }
    this.currentDate = new Date(this.currentDate);
    this.updateView();
  }

  goToToday(): void {
    this.currentDate = new Date();
    this.updateView();
  }

  setViewMode(mode: 'day' | 'week'): void {
    this.viewMode = mode;
    this.updateView();
  }

  getAppointmentsForSlot(day: Date, hour: number): Appointment[] {
    return this.appointments.filter(apt => {
      const start = new Date(apt.startTime);
      return start.toDateString() === day.toDateString() && start.getHours() === hour;
    });
  }

  isToday(date: Date): boolean {
    const today = new Date();
    return date.toDateString() === today.toDateString();
  }

  formatDayHeader(date: Date): string {
    return date.toLocaleDateString('fr-FR', { weekday: 'short', day: 'numeric' });
  }

  formatMonthYear(): string {
    return this.currentDate.toLocaleDateString('fr-FR', { month: 'long', year: 'numeric' });
  }

  private formatDate(date: Date): string {
    return date.toISOString().split('T')[0];
  }

  getStatusClass(status: string): string {
    return 'apt-' + status.toLowerCase().replace('_', '-');
  }

  confirmAppointment(apt: Appointment): void {
    const garageId = this.authService.getGarageId();
    if (!garageId) return;
    this.appointmentService.confirmAppointment(garageId, apt.id).subscribe({
      next: () => this.updateView()
    });
  }

  cancelAppointment(apt: Appointment): void {
    if (!confirm('Annuler ce rendez-vous ?')) return;
    const garageId = this.authService.getGarageId();
    if (!garageId) return;
    this.appointmentService.cancelAppointment(garageId, apt.id).subscribe({
      next: () => this.updateView()
    });
  }
}
