import { Component, OnInit, inject } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { AppointmentService } from '../../../core/services/appointment.service';
import { AuthService } from '../../../core/services/auth.service';
import { Appointment } from '../../../core/models/appointment.model';
import { RepairOrderService } from '../../../core/services/repair-order.service';
import { RepairOrder } from '../../../core/models/repair-order.model';
import { StatusLabelPipe } from '../../../shared/pipes/status-label.pipe';
import { SpinnerComponent } from '../../../shared/components/spinner/spinner.component';
import { BadgeComponent } from '../../../shared/components/badge/badge.component';

@Component({
  selector: 'app-my-schedule',
  standalone: true,
  imports: [CommonModule, FormsModule, RouterLink, SpinnerComponent, BadgeComponent, StatusLabelPipe],
  templateUrl: './my-schedule.component.html',
  styleUrl: './my-schedule.component.scss'
})
export class MyScheduleComponent implements OnInit {
  private appointmentService = inject(AppointmentService);
  private authService = inject(AuthService);
  private repairOrderService = inject(RepairOrderService);

  selectedDate = this.todayLocalDate();
  appointments: Appointment[] = [];
  /** OR qui me sont affectés et pas encore terminés : ce que j'ai sur les ponts. */
  myOrders: RepairOrder[] = [];
  loading = true;

  get currentUser() {
    return this.authService.getCurrentUser();
  }

  ngOnInit(): void {
    this.loadAppointments();
    this.loadMyOrders();
  }

  /**
   * Par l'identifiant du compte. Un profil mémorisé avant la v0.97 n'a pas d'identifiant :
   * on retombe sur le nom, comme avant, jusqu'à la connexion suivante.
   */
  private isMine(mechanicId: string | undefined, mechanicFullName: string | undefined): boolean {
    const user = this.authService.getCurrentUser();
    if (!user) return false;
    if (user.userId) return mechanicId === user.userId;
    return (mechanicFullName || '').trim().toLowerCase() === `${user.firstName} ${user.lastName}`.trim().toLowerCase();
  }

  loadMyOrders(): void {
    const garageId = this.authService.getGarageId();
    if (!garageId) return;
    const active = ['DRAFT', 'OPEN', 'IN_PROGRESS', 'WAITING_PARTS'];
    this.repairOrderService.getRepairOrders(garageId, 0, 200).subscribe({
      next: (page) => {
        this.myOrders = ((page?.content || []) as RepairOrder[])
          .filter(o => active.includes(o.status) && this.isMine(o.mechanicId, o.mechanicFullName));
      },
      error: () => { this.myOrders = []; }
    });
  }

  loadAppointments(): void {
    const garageId = this.authService.getGarageId();
    const user = this.authService.getCurrentUser();
    if (!garageId || !user) {
      this.loading = false;
      return;
    }

    this.loading = true;
    this.appointmentService.getAppointments(garageId, this.selectedDate).subscribe({
      next: (appointments) => {
        this.appointments = (appointments || [])
          .filter(apt => this.isMine(apt.mechanicId, apt.mechanicFullName))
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
