import { Component, OnInit, inject } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { AppointmentService } from '../../../core/services/appointment.service';
import { RepairOrderService } from '../../../core/services/repair-order.service';
import { AuthService } from '../../../core/services/auth.service';
import { Appointment } from '../../../core/models/appointment.model';
import { BadgeComponent, SpinnerComponent, CardComponent } from '../../../shared/components';
import { ToastService } from '../../../shared/components/toast/toast.service';

interface StatusTab {
  label: string;
  value: string;
}

@Component({
  selector: 'app-appointment-list',
  standalone: true,
  imports: [CommonModule, FormsModule, RouterLink, BadgeComponent, SpinnerComponent, CardComponent],
  templateUrl: './appointment-list.component.html',
  styleUrl: './appointment-list.component.scss'
})
export class AppointmentListComponent implements OnInit {
  private appointmentService = inject(AppointmentService);
  private repairOrderService = inject(RepairOrderService);
  private authService = inject(AuthService);
  private toastService = inject(ToastService);

  appointments: Appointment[] = [];
  loading = true;
  selectedDate: string;
  activeFilter = 'ALL';
  searchQuery = '';
  creatingRO: Record<string, boolean> = {};

  statusTabs: StatusTab[] = [
    { label: 'Tous', value: 'ALL' },
    { label: 'En attente', value: 'PENDING' },
    { label: 'Confirmé', value: 'CONFIRMED' },
    { label: 'En cours', value: 'IN_PROGRESS' },
    { label: 'Terminé', value: 'COMPLETED' },
    { label: 'Annulé', value: 'CANCELLED' }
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
        this.loading = false;
      },
      error: () => {
        this.loading = false;
      }
    });
  }

  get filteredAppointments(): Appointment[] {
    let result = this.appointments;

    // Filter by status
    if (this.activeFilter !== 'ALL') {
      result = result.filter(apt => apt.status === this.activeFilter);
    }

    // Filter by search query
    if (this.searchQuery.trim()) {
      const query = this.searchQuery.toLowerCase().trim();
      result = result.filter(apt =>
        apt.clientFullName?.toLowerCase().includes(query) ||
        apt.clientPhone?.toLowerCase().includes(query) ||
        apt.vehicleInfo?.toLowerCase().includes(query) ||
        apt.serviceName?.toLowerCase().includes(query)
      );
    }

    return result;
  }

  onDateChange(): void {
    this.loadAppointments();
  }

  setFilter(status: string): void {
    this.activeFilter = status;
  }

  getFilterCount(status: string): number {
    if (status === 'ALL') return this.appointments.length;
    return this.appointments.filter(apt => apt.status === status).length;
  }

  getStatusBadgeClass(status: string): string {
    return 'badge badge-' + status.toLowerCase().replace('_', '-');
  }

  confirmAppointment(id: string): void {
    const garageId = this.authService.getGarageId();
    if (!garageId) return;
    this.appointmentService.confirmAppointment(garageId, id).subscribe({
      next: () => {
        this.toastService.success('Rendez-vous confirmé !');
        this.loadAppointments();
      },
      error: () => this.toastService.error('Erreur lors de la confirmation')
    });
  }

  startAppointment(id: string): void {
    const garageId = this.authService.getGarageId();
    if (!garageId) return;
    this.appointmentService.startAppointment(garageId, id).subscribe({
      next: () => {
        this.toastService.success('Rendez-vous démarré !');
        this.loadAppointments();
      },
      error: () => this.toastService.error('Erreur lors du démarrage')
    });
  }

  completeAppointment(id: string): void {
    const garageId = this.authService.getGarageId();
    if (!garageId) return;
    this.appointmentService.completeAppointment(garageId, id).subscribe({
      next: () => {
        this.toastService.success('Rendez-vous terminé ! 🎉');
        this.loadAppointments();
      },
      error: () => this.toastService.error('Erreur lors de la complétion')
    });
  }

  cancelAppointment(id: string): void {
    if (!confirm('Annuler ce rendez-vous ?')) return;
    const garageId = this.authService.getGarageId();
    if (!garageId) return;
    this.appointmentService.cancelAppointment(garageId, id).subscribe({
      next: () => {
        this.toastService.info('Rendez-vous annulé');
        this.loadAppointments();
      },
      error: () => this.toastService.error('Erreur lors de l\'annulation')
    });
  }

  createRepairOrder(appointmentId: string): void {
    const garageId = this.authService.getGarageId();
    if (!garageId) return;
    this.creatingRO[appointmentId] = true;
    this.repairOrderService.createFromAppointment(garageId, appointmentId).subscribe({
      next: (ro) => {
        this.toastService.success('Ordre de réparation créé ! 🔧');
        // Navigate to the new repair order
        window.location.href = '/repair-orders/' + ro.id;
      },
      error: () => {
        this.creatingRO[appointmentId] = false;
        this.toastService.error('Erreur lors de la création de l\'OR');
      }
    });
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
}
