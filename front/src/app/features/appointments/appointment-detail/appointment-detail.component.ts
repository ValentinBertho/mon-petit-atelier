import { Component, OnInit } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { ActivatedRoute, Router, RouterModule } from '@angular/router';
import { AppointmentService } from '../../../core/services/appointment.service';
import { QuoteService } from '../../../core/services/quote.service';
import { RepairOrderService } from '../../../core/services/repair-order.service';
import { AuthService } from '../../../core/services/auth.service';
import { MechanicService } from '../../../core/services/mechanic.service';
import { Appointment } from '../../../core/models/appointment.model';
import { SpinnerComponent } from '../../../shared/components/spinner/spinner.component';
import { BadgeComponent } from '../../../shared/components/badge/badge.component';

interface WorkflowStep {
  label: string;
  done: boolean;
  active: boolean;
}

interface NextAction {
  label: string;
  type: 'status' | 'quote' | 'none';
  status?: string;
}

@Component({
  selector: 'app-appointment-detail',
  standalone: true,
  imports: [CommonModule, RouterModule, FormsModule, SpinnerComponent, BadgeComponent],
  templateUrl: './appointment-detail.component.html',
  styleUrls: ['./appointment-detail.component.scss']
})
export class AppointmentDetailComponent implements OnInit {
  appointment: Appointment | null = null;
  loading = true;
  error = '';
  creatingQuote = false;
  assigningMechanic = false;
  mechanics: any[] = [];
  selectedMechanicId = '';
  messages: any[] = [];
  newMessage = '';

  constructor(
    private route: ActivatedRoute,
    private router: Router,
    private appointmentService: AppointmentService,
    private quoteService: QuoteService,
    private repairOrderService: RepairOrderService,
    private authService: AuthService,
    private mechanicService: MechanicService
  ) {}

  ngOnInit(): void {
    const id = this.route.snapshot.paramMap.get('id');
    const garageId = this.authService.getGarageId();

    if (!id || !garageId) {
      this.error = 'Identifiant de rendez-vous ou garage manquant';
      this.loading = false;
      return;
    }

    this.loadAppointment(garageId, id);
    this.loadMechanics(garageId);
    this.loadMessages(garageId, id);
  }

  loadAppointment(garageId: string, id: string): void {
    this.loading = true;
    this.error = '';

    this.appointmentService.getAppointment(garageId, id).subscribe({
      next: (data) => {
        this.appointment = data;
        this.selectedMechanicId = data.mechanicId || '';
        this.loading = false;
      },
      error: () => {
        this.error = 'Erreur lors du chargement du rendez-vous';
        this.loading = false;
      }
    });
  }

  loadMechanics(garageId: string): void {
    this.mechanicService.getMechanics(garageId).subscribe({
      next: (mechanics) => this.mechanics = mechanics || [],
      error: () => this.mechanics = []
    });
  }

  loadMessages(garageId: string, appointmentId: string): void {
    this.appointmentService.getAppointmentMessages(garageId, appointmentId).subscribe({
      next: (messages) => this.messages = messages || [],
      error: () => this.messages = []
    });
  }

  sendMessage(): void {
    if (!this.appointment || !this.newMessage.trim()) return;
    const garageId = this.authService.getGarageId();
    if (!garageId) return;

    this.appointmentService.sendAppointmentMessage(garageId, this.appointment.id, { message: this.newMessage.trim() }).subscribe({
      next: (message) => {
        this.messages.push(message);
        this.newMessage = '';
      }
    });
  }

  getStatusLabel(status: string): string {
    const statusLabels: { [key: string]: string } = {
      PENDING: 'À traiter',
      CONFIRMED: 'Planifié',
      CANCELLED: 'Annulé',
      COMPLETED: 'Terminé',
      IN_PROGRESS: 'En atelier'
    };
    return statusLabels[status] || status;
  }

  getWorkflowSteps(): WorkflowStep[] {
    if (!this.appointment) return [];

    const hasQuote = !!this.appointment.linkedQuoteId;
    const hasRO = !!this.appointment.linkedRepairOrderId;
    const hasInvoice = !!this.appointment.linkedInvoiceId;
    const status = this.appointment.status;

    return [
      { label: 'RDV', done: true, active: !hasQuote },
      { label: 'Devis', done: hasQuote, active: hasQuote && !hasRO },
      { label: 'Intervention', done: hasRO || status === 'IN_PROGRESS' || status === 'COMPLETED', active: status === 'IN_PROGRESS' || (hasRO && !hasInvoice) },
      { label: 'Facture', done: hasInvoice, active: hasInvoice }
    ];
  }

  getNextAction(): NextAction {
    if (!this.appointment) return { label: 'Aucune action', type: 'none' };

    if (this.appointment.status === 'PENDING') {
      return { label: 'Planifier ce rendez-vous', type: 'status', status: 'CONFIRMED' };
    }
    if (this.appointment.status === 'CONFIRMED') {
      return { label: 'Démarrer l’intervention', type: 'status', status: 'IN_PROGRESS' };
    }
    if (this.appointment.status === 'IN_PROGRESS') {
      return { label: 'Clôturer l’intervention', type: 'status', status: 'COMPLETED' };
    }
    if (!this.appointment.linkedQuoteId && (this.appointment.status === 'COMPLETED' || this.appointment.status === 'CONFIRMED')) {
      return { label: 'Créer le devis', type: 'quote' };
    }

    return { label: 'Workflow terminé', type: 'none' };
  }

  runNextAction(): void {
    const action = this.getNextAction();
    if (action.type === 'status' && action.status) {
      this.updateStatus(action.status);
      return;
    }
    if (action.type === 'quote') {
      this.createQuote();
    }
  }

  updateStatus(newStatus: string): void {
    if (!this.appointment) return;
    const garageId = this.authService.getGarageId();
    if (!garageId) return;

    this.appointmentService.updateAppointmentStatus(garageId, this.appointment.id, newStatus).subscribe({
      next: (updated) => this.appointment = updated
    });
  }

  editAppointment(): void {
    if (this.appointment) {
      this.router.navigate(['/appointments', this.appointment.id, 'edit']);
    }
  }

  assignMechanic(): void {
    if (!this.appointment || !this.selectedMechanicId) return;
    const garageId = this.authService.getGarageId();
    if (!garageId) return;
    this.assigningMechanic = true;

    this.appointmentService.assignMechanic(garageId, this.appointment.id, this.selectedMechanicId).subscribe({
      next: (updated) => {
        this.appointment = updated;
        this.assigningMechanic = false;
      },
      error: () => this.assigningMechanic = false
    });
  }

  createQuote(): void {
    if (!this.appointment) return;
    const garageId = this.authService.getGarageId();
    if (!garageId) return;

    this.creatingQuote = true;
    this.quoteService.createFromAppointment(garageId, this.appointment.id).subscribe({
      next: (quote) => this.router.navigate(['/quotes', quote.id]),
      error: () => this.creatingQuote = false
    });
  }

  createRepairOrder(): void {
    if (!this.appointment) return;
    const garageId = this.authService.getGarageId();
    if (!garageId) return;

    this.repairOrderService.createFromAppointment(garageId, this.appointment.id).subscribe({
      next: (repairOrder) => this.router.navigate(['/repair-orders', repairOrder.id])
    });
  }

  cancelAppointment(): void {
    if (!this.appointment || !confirm('Annuler ce rendez-vous ?')) return;
    const garageId = this.authService.getGarageId();
    if (!garageId) return;

    this.appointmentService.cancelAppointment(garageId, this.appointment.id).subscribe({
      next: (updated) => this.appointment = updated
    });
  }
}
