import { Component, OnInit, AfterViewChecked, ViewChild, ElementRef, inject } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { ActivatedRoute, Router, RouterModule } from '@angular/router';
import { AppointmentService } from '../../../core/services/appointment.service';
import { QuoteService } from '../../../core/services/quote.service';
import { RepairOrderService } from '../../../core/services/repair-order.service';
import { AuthService } from '../../../core/services/auth.service';
import { MechanicService } from '../../../core/services/mechanic.service';
import { MessageTemplateService } from '../../../core/services/message-template.service';
import { Appointment } from '../../../core/models/appointment.model';
import { SpinnerComponent } from '../../../shared/components/spinner/spinner.component';
import { BadgeComponent } from '../../../shared/components/badge/badge.component';
import { BreadcrumbComponent, BreadcrumbItem } from '../../../shared/components/breadcrumb/breadcrumb.component';
import { InternalNotesComponent } from '../../../shared/components/internal-notes/internal-notes.component';
import { ToastService } from '../../../shared/components/toast/toast.service';

interface WorkflowStep {
  label: string;
  done: boolean;
  active: boolean;
  optional?: boolean;
}

interface NextAction {
  label: string;
  type: 'status' | 'quote' | 'repair-order' | 'navigate' | 'none';
  status?: string;
  route?: string[];
}

@Component({
  selector: 'app-appointment-detail',
  standalone: true,
  imports: [CommonModule, RouterModule, FormsModule, SpinnerComponent, BadgeComponent, BreadcrumbComponent, InternalNotesComponent],
  templateUrl: './appointment-detail.component.html',
  styleUrls: ['./appointment-detail.component.scss']
})
export class AppointmentDetailComponent implements OnInit, AfterViewChecked {
  @ViewChild('messagesThread') private messagesThread?: ElementRef<HTMLElement>;
  private shouldScrollMessages = false;
  appointment: Appointment | null = null;
  loading = true;

  get breadcrumbs(): BreadcrumbItem[] {
    const items: BreadcrumbItem[] = [{ label: 'Rendez-vous', link: '/appointments' }];
    if (this.appointment) {
      const d = new Date(this.appointment.startTime);
      items.push({ label: `${this.appointment.clientFullName} — ${d.toLocaleDateString('fr-FR', { day: '2-digit', month: '2-digit', year: 'numeric' })}` });
    }
    return items;
  }
  error = '';
  creatingQuote = false;
  creatingRepairOrder = false;
  assigningMechanic = false;
  mechanics: any[] = [];
  selectedMechanicId = '';
  messages: any[] = [];
  newMessage = '';

  private messageTemplateService = inject(MessageTemplateService);
  get messageTemplates(): string[] { return this.messageTemplateService.getTemplates(); }

  constructor(
    private route: ActivatedRoute,
    private router: Router,
    private appointmentService: AppointmentService,
    private quoteService: QuoteService,
    private repairOrderService: RepairOrderService,
    private authService: AuthService,
    private mechanicService: MechanicService,
    private toastService: ToastService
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

  ngAfterViewChecked(): void {
    if (this.shouldScrollMessages) {
      this.scrollMessagesToBottom();
      this.shouldScrollMessages = false;
    }
  }

  private scrollMessagesToBottom(): void {
    const el = this.messagesThread?.nativeElement;
    if (el) el.scrollTop = el.scrollHeight;
  }

  loadMessages(garageId: string, appointmentId: string): void {
    this.appointmentService.getAppointmentMessages(garageId, appointmentId).subscribe({
      next: (messages) => {
        this.messages = messages || [];
        this.shouldScrollMessages = true;
      },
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
        this.shouldScrollMessages = true;
        this.toastService.success('Message envoyé.');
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

    const quoteDone = hasQuote || hasRO;
    const quoteOptional = !hasQuote && hasRO;

    return [
      { label: 'RDV accepté', done: status !== 'PENDING' && status !== 'CANCELLED', active: status === 'PENDING' },
      { label: 'Devis', done: quoteDone, active: hasQuote && !hasRO, optional: quoteOptional },
      { label: 'OR', done: hasRO, active: hasRO && status === 'CONFIRMED' },
      { label: 'Intervention', done: status === 'COMPLETED', active: status === 'IN_PROGRESS' },
      { label: 'Facture', done: hasInvoice, active: status === 'COMPLETED' && hasRO && !hasInvoice }
    ];
  }

  getNextAction(): NextAction {
    if (!this.appointment) return { label: 'Aucune action', type: 'none' };

    const hasQuote = !!this.appointment.linkedQuoteId;
    const hasRO = !!this.appointment.linkedRepairOrderId;
    const hasInvoice = !!this.appointment.linkedInvoiceId;

    if (this.appointment.status === 'PENDING') {
      return { label: 'Accepter le rendez-vous', type: 'status', status: 'CONFIRMED' };
    }

    if (this.appointment.status === 'CONFIRMED' && !hasQuote && !hasRO) {
      return { label: 'Créer le devis', type: 'quote' };
    }

    if (this.appointment.status === 'CONFIRMED' && hasQuote && !hasRO && this.appointment.linkedQuoteId) {
      return { label: 'Créer l’OR depuis le devis', type: 'navigate', route: ['/quotes', this.appointment.linkedQuoteId] };
    }

    if (this.appointment.status === 'CONFIRMED' && hasRO) {
      return { label: 'Démarrer l’intervention', type: 'status', status: 'IN_PROGRESS' };
    }

    if (this.appointment.status === 'IN_PROGRESS') {
      return { label: 'Terminer l’intervention', type: 'status', status: 'COMPLETED' };
    }

    if (this.appointment.status === 'COMPLETED' && hasRO && !hasInvoice && this.appointment.linkedRepairOrderId) {
      return { label: 'Facturer depuis l’OR', type: 'navigate', route: ['/repair-orders', this.appointment.linkedRepairOrderId] };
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
      return;
    }
    if (action.type === 'repair-order') {
      this.createRepairOrder();
      return;
    }
    if (action.type === 'navigate' && action.route) {
      this.router.navigate(action.route);
    }
  }

  updateStatus(newStatus: string): void {
    if (!this.appointment) return;
    const garageId = this.authService.getGarageId();
    if (!garageId) return;

    this.appointmentService.updateAppointmentStatus(garageId, this.appointment.id, newStatus).subscribe({
      next: (updated) => { this.appointment = updated; this.toastService.success('Statut mis à jour.'); }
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
        this.toastService.success('Mécanicien assigné.');
      },
      error: () => { this.assigningMechanic = false; this.toastService.error('Impossible d\'assigner le mécanicien.'); }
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

    this.creatingRepairOrder = true;
    this.repairOrderService.createFromAppointment(garageId, this.appointment.id).subscribe({
      next: (repairOrder) => this.router.navigate(['/repair-orders', repairOrder.id]),
      error: () => this.creatingRepairOrder = false
    });
  }

  handleEnterKey(event: Event): void {
    if (!(event as KeyboardEvent).shiftKey) {
      event.preventDefault();
      this.sendMessage();
    }
  }

  cancelAppointment(): void {
    if (!this.appointment || !confirm('Annuler ce rendez-vous ?')) return;
    const garageId = this.authService.getGarageId();
    if (!garageId) return;

    this.appointmentService.cancelAppointment(garageId, this.appointment.id).subscribe({
      next: (updated) => { this.appointment = updated; this.toastService.success('Rendez-vous annulé.'); }
    });
  }
}
