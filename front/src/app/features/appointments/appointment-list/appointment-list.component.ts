import { Component, OnInit, inject } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { AppointmentService } from '../../../core/services/appointment.service';
import { RepairOrderService } from '../../../core/services/repair-order.service';
import { AuthService } from '../../../core/services/auth.service';
import { Appointment } from '../../../core/models/appointment.model';

@Component({
  selector: 'app-appointment-list',
  standalone: true,
  imports: [CommonModule, FormsModule, RouterLink],
  templateUrl: './appointment-list.component.html',
  styleUrl: './appointment-list.component.scss'
})
export class AppointmentListComponent implements OnInit {
  private appointmentService = inject(AppointmentService);
  private repairOrderService = inject(RepairOrderService);
  private authService = inject(AuthService);

  appointments: Appointment[] = [];
  filteredAppointments: Appointment[] = [];
  loading = true;
  selectedDate: string;
  selectedStatus: string = 'ALL';
  creatingRO: Record<string, boolean> = {};

  statusOptions = [
    { value: 'ALL', label: 'Tous les statuts' },
    { value: 'PENDING', label: 'En attente' },
    { value: 'CONFIRMED', label: 'Confirmé' },
    { value: 'IN_PROGRESS', label: 'En cours' },
    { value: 'COMPLETED', label: 'Terminé' },
    { value: 'CANCELLED', label: 'Annulé' }
  ];

  constructor() {
    this.selectedDate = new Date().toISOString().split('T')[0];
  }

  ngOnInit(): void {
    this.loadAppointments();
  }

  loadAppointments(): void {
    const garageId = this.authService.getGarageId();
    if (!garageId) return;

    this.loading = true;
    this.appointmentService.getAppointments(garageId, this.selectedDate).subscribe({
      next: (data) => {
        this.appointments = data;
        this.applyFilters();
        this.loading = false;
      },
      error: () => {
        this.loading = false;
      }
    });
  }

  applyFilters(): void {
    this.filteredAppointments = this.appointments.filter(apt => {
      if (this.selectedStatus !== 'ALL' && apt.status !== this.selectedStatus) {
        return false;
      }
      return true;
    });
  }

  onDateChange(): void {
    this.loadAppointments();
  }

  onStatusChange(): void {
    this.applyFilters();
  }

  getStatusBadgeClass(status: string): string {
    return 'badge badge-' + status.toLowerCase().replace('_', '-');
  }

  confirmAppointment(id: string): void {
    const garageId = this.authService.getGarageId();
    if (!garageId) return;
    this.appointmentService.confirmAppointment(garageId, id).subscribe({
      next: () => this.loadAppointments()
    });
  }

  startAppointment(id: string): void {
    const garageId = this.authService.getGarageId();
    if (!garageId) return;
    this.appointmentService.startAppointment(garageId, id).subscribe({
      next: () => this.loadAppointments()
    });
  }

  completeAppointment(id: string): void {
    const garageId = this.authService.getGarageId();
    if (!garageId) return;
    this.appointmentService.completeAppointment(garageId, id).subscribe({
      next: () => this.loadAppointments()
    });
  }

  cancelAppointment(id: string): void {
    if (!confirm('Annuler ce rendez-vous ?')) return;
    const garageId = this.authService.getGarageId();
    if (!garageId) return;
    this.appointmentService.cancelAppointment(garageId, id).subscribe({
      next: () => this.loadAppointments()
    });
  }

  createRepairOrder(appointmentId: string): void {
    const garageId = this.authService.getGarageId();
    if (!garageId) return;
    this.creatingRO[appointmentId] = true;
    this.repairOrderService.createFromAppointment(garageId, appointmentId).subscribe({
      next: (ro) => {
        // Navigate to the new repair order
        window.location.href = '/repair-orders/' + ro.id;
      },
      error: () => {
        this.creatingRO[appointmentId] = false;
      }
    });
  }
}
