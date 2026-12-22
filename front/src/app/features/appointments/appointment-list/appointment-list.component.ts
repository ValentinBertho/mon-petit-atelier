import { Component, OnInit, OnDestroy, inject, HostListener } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { Router, RouterLink } from '@angular/router';
import { AppointmentService } from '../../../core/services/appointment.service';
import { RepairOrderService } from '../../../core/services/repair-order.service';
import { AuthService } from '../../../core/services/auth.service';
import { Appointment, isAppointmentToBill } from '../../../core/models/appointment.model';
import { ModuleService } from '../../../core/services/module.service';
import { BadgeComponent, SpinnerComponent, CardComponent } from '../../../shared/components';
import { ToastService } from '../../../shared/components/toast/toast.service';
import { ConfirmDialogService } from '../../../shared/services/confirm-dialog.service';

interface StatusTab {
  label: string;
  value: string;
}

interface PrimaryAction {
  key: 'confirm' | 'start' | 'complete' | 'bill';
  label: string;
  btnClass: string;
}

@Component({
  selector: 'app-appointment-list',
  standalone: true,
  imports: [CommonModule, FormsModule, RouterLink, BadgeComponent, SpinnerComponent, CardComponent],
  templateUrl: './appointment-list.component.html',
  styleUrl: './appointment-list.component.scss'
})
export class AppointmentListComponent implements OnInit, OnDestroy {
  private appointmentService = inject(AppointmentService);
  private repairOrderService = inject(RepairOrderService);
  private authService = inject(AuthService);
  private router = inject(Router);
  private toastService = inject(ToastService);
  private confirmService = inject(ConfirmDialogService);

  appointments: Appointment[] = [];
  loading = true;
  selectedDate = '';
  activeFilter = 'ALL';
  searchQuery = '';
  creatingRO: Record<string, boolean> = {};

  // ── CRM split-view ────────────────────────────────────────────────────────
  selectedAppointment: Appointment | null = null;
  isDesktop = false;

  statusTabs: StatusTab[] = [
    { label: 'Tous', value: 'ALL' },
    { label: 'À traiter', value: 'PENDING' },
    { label: 'Planifié', value: 'CONFIRMED' },
    { label: 'En atelier', value: 'IN_PROGRESS' },
    { label: 'Terminé', value: 'COMPLETED' },
    { label: 'Annulé', value: 'CANCELLED' }
  ];

  readonly statusLabels: Record<string, string> = {
    PENDING: 'À traiter',
    CONFIRMED: 'Planifié',
    IN_PROGRESS: 'En atelier',
    COMPLETED: 'Terminé',
    CANCELLED: 'Annulé'
  };

  ngOnInit(): void {
    this.checkViewport();
    this.loadAppointments();
  }

  ngOnDestroy(): void {}

  @HostListener('window:resize')
  checkViewport(): void {
    this.isDesktop = window.innerWidth >= 1024;
    if (!this.isDesktop) this.selectedAppointment = null;
  }

  selectAppointment(apt: Appointment): void {
    if (!this.isDesktop) {
      this.router.navigate(['/appointments', apt.id]);
      return;
    }
    this.selectedAppointment = this.selectedAppointment?.id === apt.id ? null : apt;
  }

  closeRail(): void {
    this.selectedAppointment = null;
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
      const q = this.searchQuery.toLowerCase().trim();
      result = result.filter(apt =>
        apt.clientFullName?.toLowerCase().includes(q) ||
        apt.clientPhone?.toLowerCase().includes(q) ||
        apt.vehicleInfo?.toLowerCase().includes(q) ||
        apt.serviceName?.toLowerCase().includes(q)
      );
    }

    return result;
  }

  onDateChange(): void {
    this.loadAppointments();
  }

  setFilter(status: string): void {
    this.activeFilter = status;
    this.selectedAppointment = null;
  }

  getFilterCount(status: string): number {
    if (status === 'ALL') return this.appointments.length;
    return this.appointments.filter(apt => apt.status === status).length;
  }

  private moduleService = inject(ModuleService);

  /** Terminé, sans OR ni facture : le gérant peut le facturer tout de suite. */
  canBill(appointment: Appointment): boolean {
    return isAppointmentToBill(appointment) && this.authService.isGarageOwner() && this.moduleService.hasCommercial;
  }

  getPrimaryAction(apt: Appointment): PrimaryAction | null {
    switch (apt.status) {
      case 'PENDING':    return { key: 'confirm',  label: 'Planifier', btnClass: 'btn btn-sm btn-primary' };
      case 'CONFIRMED':  return { key: 'start',    label: 'Démarrer',  btnClass: 'btn btn-sm btn-primary' };
      case 'IN_PROGRESS':return { key: 'complete', label: 'Clôturer',  btnClass: 'btn btn-sm btn-success' };
      case 'COMPLETED':  return this.canBill(apt) ? { key: 'bill', label: 'Facturer', btnClass: 'btn btn-sm btn-primary' } : null;
      default:           return null;
    }
  }

  runPrimaryAction(apt: Appointment): void {
    const action = this.getPrimaryAction(apt);
    if (!action) return;
    if (action.key === 'confirm')  this.confirmAppointment(apt.id);
    if (action.key === 'start')    this.startAppointment(apt.id);
    if (action.key === 'complete') this.completeAppointment(apt.id);
    if (action.key === 'bill')     this.router.navigate(['/appointments', apt.id], { queryParams: { facturer: 1 } });
  }

  canCreateRepairOrder(apt: Appointment): boolean {
    return (apt.status === 'CONFIRMED' || apt.status === 'IN_PROGRESS' || apt.status === 'COMPLETED')
      && !apt.linkedRepairOrderId;
  }

  confirmAppointment(id: string): void {
    const garageId = this.authService.getGarageId();
    if (!garageId) return;
    this.appointmentService.confirmAppointment(garageId, id).subscribe({
      next: () => { this.toastService.success('Rendez-vous planifié'); this.loadAppointments(); },
      error: () => this.toastService.error('Erreur lors de la confirmation')
    });
  }

  startAppointment(id: string): void {
    const garageId = this.authService.getGarageId();
    if (!garageId) return;
    this.appointmentService.startAppointment(garageId, id).subscribe({
      next: () => { this.toastService.success('Intervention démarrée'); this.loadAppointments(); },
      error: () => this.toastService.error('Erreur lors du démarrage')
    });
  }

  completeAppointment(id: string): void {
    const garageId = this.authService.getGarageId();
    if (!garageId) return;
    this.appointmentService.completeAppointment(garageId, id).subscribe({
      next: () => { this.toastService.success('Intervention clôturée'); this.loadAppointments(); },
      error: () => this.toastService.error('Erreur lors de la complétion')
    });
  }

  async cancelAppointment(id: string): Promise<void> {
    if (!await this.confirmService.confirm('Annuler ce rendez-vous ?')) return;
    const garageId = this.authService.getGarageId();
    if (!garageId) return;
    this.appointmentService.cancelAppointment(garageId, id).subscribe({
      next: () => {
        this.toastService.info('Rendez-vous annulé');
        if (this.selectedAppointment?.id === id) this.selectedAppointment = null;
        this.loadAppointments();
      },
      error: () => this.toastService.error('Erreur lors de l\'annulation')
    });
  }

  /** Le créneau est passé et le client n'est jamais venu — distinct d'une annulation prévenue. */
  isNoShowCandidate(apt: Appointment): boolean {
    if (apt.status !== 'PENDING' && apt.status !== 'CONFIRMED') return false;
    return !!apt.startTime && new Date(apt.startTime).getTime() < Date.now();
  }

  async markNoShow(id: string): Promise<void> {
    if (!await this.confirmService.confirm(
      'Marquer ce rendez-vous comme « non présenté » ? Le client ne sera pas notifié.')) return;
    const garageId = this.authService.getGarageId();
    if (!garageId) return;
    this.appointmentService.markNoShow(garageId, id).subscribe({
      next: () => {
        this.toastService.info('Rendez-vous marqué non présenté');
        if (this.selectedAppointment?.id === id) this.selectedAppointment = null;
        this.loadAppointments();
      },
      error: (err) => this.toastService.error(
        err?.error?.message || 'Erreur lors du marquage')
    });
  }

  createRepairOrder(apt: Appointment, event: Event): void {
    event.stopPropagation();
    const garageId = this.authService.getGarageId();
    if (!garageId) return;
    this.creatingRO[apt.id] = true;
    this.repairOrderService.createFromAppointment(garageId, apt.id).subscribe({
      next: (ro) => {
        this.toastService.success('Ordre de réparation créé !');
        this.router.navigate(['/repair-orders', ro.id]);
      },
      error: () => {
        this.creatingRO[apt.id] = false;
        this.toastService.error('Erreur lors de la création de l\'OR');
      }
    });
  }

  getStatusLabel(status: string): string {
    return this.statusLabels[status] || status;
  }
}
