import { Component, OnInit, inject } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { Router, RouterLink } from '@angular/router';
import { AppointmentService } from '../../../core/services/appointment.service';
import { RepairOrderService } from '../../../core/services/repair-order.service';
import { AuthService } from '../../../core/services/auth.service';
import { Appointment } from '../../../core/models/appointment.model';
import { BadgeComponent, SpinnerComponent, CardComponent } from '../../../shared/components';
import { ToastService } from '../../../shared/components/toast/toast.service';
import { SwipeActionDirective } from '../../../shared/directives/swipe-action.directive';

interface StatusTab {
  label: string;
  value: string;
}

interface PrimaryAction {
  key: 'confirm' | 'start' | 'complete' | 'done';
  label: string;
  btnClass: string;
}

@Component({
  selector: 'app-appointment-list',
  standalone: true,
  imports: [CommonModule, FormsModule, RouterLink, BadgeComponent, SpinnerComponent, CardComponent, SwipeActionDirective],
  templateUrl: './appointment-list.component.html',
  styleUrl: './appointment-list.component.scss'
})
export class AppointmentListComponent implements OnInit {
  private appointmentService = inject(AppointmentService);
  private repairOrderService = inject(RepairOrderService);
  private authService = inject(AuthService);
  private router = inject(Router);
  private toastService = inject(ToastService);

  appointments: Appointment[] = [];
  loading = true;
  selectedDate: string;
  activeFilter = 'ALL';
  searchQuery = '';
  creatingRO: Record<string, boolean> = {};

  statusTabs: StatusTab[] = [
    { label: 'Tous', value: 'ALL' },
    { label: 'À traiter', value: 'PENDING' },
    { label: 'Planifié', value: 'CONFIRMED' },
    { label: 'En atelier', value: 'IN_PROGRESS' },
    { label: 'Terminé', value: 'COMPLETED' },
    { label: 'Annulé', value: 'CANCELLED' }
  ];

  constructor() {
    this.selectedDate = '';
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

    if (this.activeFilter !== 'ALL') {
      result = result.filter(apt => apt.status === this.activeFilter);
    }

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

  runPrimaryAction(appointment: Appointment): void {
    const action = this.getPrimaryAction(appointment);
    if (!action) return;

    if (action.key === 'confirm') this.confirmAppointment(appointment.id);
    if (action.key === 'start') this.startAppointment(appointment.id);
    if (action.key === 'complete') this.completeAppointment(appointment.id);
  }

  onSwipeLeft(appointment: Appointment): void {
    this.runPrimaryAction(appointment);
  }

  onSwipeRight(appointment: Appointment): void {
    this.router.navigate(['/appointments', appointment.id]);
  }

  getPrimaryAction(appointment: Appointment): PrimaryAction | null {
    switch (appointment.status) {
      case 'PENDING':
        return { key: 'confirm', label: 'Planifier', btnClass: 'btn btn-sm btn-primary' };
      case 'CONFIRMED':
        return { key: 'start', label: 'Démarrer', btnClass: 'btn btn-sm btn-primary' };
      case 'IN_PROGRESS':
        return { key: 'complete', label: 'Clôturer', btnClass: 'btn btn-sm btn-success' };
      default:
        return null;
    }
  }

  canCreateRepairOrder(appointment: Appointment): boolean {
    return (appointment.status === 'CONFIRMED' || appointment.status === 'IN_PROGRESS' || appointment.status === 'COMPLETED')
      && !appointment.linkedRepairOrderId;
  }

  confirmAppointment(id: string): void {
    const garageId = this.authService.getGarageId();
    if (!garageId) return;
    this.appointmentService.confirmAppointment(garageId, id).subscribe({
      next: () => {
        this.toastService.success('Rendez-vous planifié');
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
        this.toastService.success('Intervention démarrée');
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
        this.toastService.success('Intervention clôturée');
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
      PENDING: 'À traiter',
      CONFIRMED: 'Planifié',
      IN_PROGRESS: 'En atelier',
      COMPLETED: 'Terminé',
      CANCELLED: 'Annulé'
    };
    return labels[status] || status;
  }
}
