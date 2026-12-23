import { Component, OnInit, AfterViewChecked, ViewChild, ElementRef, inject } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { ActivatedRoute, Router, RouterModule } from '@angular/router';
import { AppointmentService } from '../../../core/services/appointment.service';
import { QuoteService } from '../../../core/services/quote.service';
import { RepairOrderService } from '../../../core/services/repair-order.service';
import { VehicleReceptionService } from '../../../core/services/vehicle-reception.service';
import { AuthService } from '../../../core/services/auth.service';
import { MechanicService } from '../../../core/services/mechanic.service';
import { MessageTemplateService } from '../../../core/services/message-template.service';
import { Appointment, isAppointmentToBill } from '../../../core/models/appointment.model';
import { ModuleService } from '../../../core/services/module.service';
import { AppointmentBillingComponent } from '../appointment-billing/appointment-billing.component';
import { BookingMatchComponent } from '../booking-match/booking-match.component';
import { SpinnerComponent } from '../../../shared/components/spinner/spinner.component';
import { BadgeComponent } from '../../../shared/components/badge/badge.component';
import { BreadcrumbComponent, BreadcrumbItem } from '../../../shared/components/breadcrumb/breadcrumb.component';
import { InternalNotesComponent } from '../../../shared/components/internal-notes/internal-notes.component';
import { ToastService } from '../../../shared/components/toast/toast.service';
import { ConfirmDialogService } from '../../../shared/services/confirm-dialog.service';
import { avatarTone } from '../../../shared/utils/avatar-tone';

interface WorkflowStep {
  label: string;
  done: boolean;
  active: boolean;
  optional?: boolean;
}

interface NextAction {
  label: string;
  type: 'status' | 'quote' | 'repair-order' | 'bill' | 'navigate' | 'none';
  status?: string;
  route?: string[];
}

@Component({
  selector: 'app-appointment-detail',
  standalone: true,
  imports: [
    CommonModule, RouterModule, FormsModule,
    SpinnerComponent, BadgeComponent, BreadcrumbComponent,
    InternalNotesComponent, AppointmentBillingComponent, BookingMatchComponent,
  ],
  templateUrl: './appointment-detail.component.html',
  styleUrls: ['./appointment-detail.component.scss']
})
export class AppointmentDetailComponent implements OnInit, AfterViewChecked {
  @ViewChild('messagesThread') private messagesThread?: ElementRef<HTMLElement>;
  private shouldScrollMessages = false;

  appointment: Appointment | null = null;
  loading = true;
  error = '';
  creatingQuote = false;
  creatingRepairOrder = false;
  assigningMechanic = false;
  mechanics: any[] = [];
  selectedMechanicId = '';
  messages: any[] = [];
  newMessage = '';
  receptions: any[] = [];

  /** Toggle the inline mechanic-reassignment form */
  showMechanicEdit = false;

  get breadcrumbs(): BreadcrumbItem[] {
    const items: BreadcrumbItem[] = [{ label: 'Rendez-vous', link: '/appointments' }];
    if (this.appointment) {
      const d = new Date(this.appointment.startTime);
      items.push({ label: `${this.appointment.clientFullName} — ${d.toLocaleDateString('fr-FR', { day: '2-digit', month: '2-digit', year: 'numeric' })}` });
    }
    return items;
  }

  showBilling = false;
  private moduleService = inject(ModuleService);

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
    private receptionService: VehicleReceptionService,
    private toastService: ToastService,
    private confirmService: ConfirmDialogService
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
        if (data.vehicleId) this.loadReceptions(garageId, data.vehicleId);
        // Depuis « À traiter » ou l'agenda : la fenêtre de facturation s'ouvre directement.
        if (this.route.snapshot.queryParamMap.get('facturer') && this.canBill()) this.showBilling = true;
      },
      error: () => {
        this.error = 'Erreur lors du chargement du rendez-vous';
        this.loading = false;
      }
    });
  }

  reload(): void {
    this.loadAppointment(this.authService.getGarageId() ?? '', this.appointment!.id);
  }

  loadReceptions(garageId: string, vehicleId: string): void {
    this.receptionService.getByVehicle(garageId, vehicleId).subscribe({
      next: (list) => {
        const all = list || [];
        if (!this.appointment) { this.receptions = []; return; }
        const apptDate = new Date(this.appointment.startTime);
        const minTs = new Date(apptDate); minTs.setDate(minTs.getDate() - 1); minTs.setHours(0, 0, 0, 0);
        const maxTs = new Date(apptDate); maxTs.setDate(maxTs.getDate() + 1); maxTs.setHours(23, 59, 59, 999);
        this.receptions = all
          .filter(r => {
            const t = new Date(r.createdAt).getTime();
            return t >= minTs.getTime() && t <= maxTs.getTime();
          })
          .sort((a, b) => new Date(b.createdAt).getTime() - new Date(a.createdAt).getTime());
      },
      error: () => this.receptions = []
    });
  }

  getReceptionLabel(type: string): string {
    return type === 'EXIT' ? 'Sortie' : 'Entrée';
  }

  goToCreateReception(receptionType: 'ENTRY' | 'EXIT'): void {
    if (!this.appointment?.vehicleId) {
      this.toastService.error('Aucun véhicule associé au RDV.');
      return;
    }
    const queryParams: any = { type: receptionType };
    if (this.appointment.linkedRepairOrderId) queryParams.repairOrderId = this.appointment.linkedRepairOrderId;
    this.router.navigate(['/vehicles', this.appointment.vehicleId, 'reception'], { queryParams });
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
      PENDING: 'À confirmer',
      CONFIRMED: 'Confirmé',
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
      {
        label: status === 'PENDING' ? 'RDV à confirmer' : 'RDV confirmé',
        done: ['CONFIRMED', 'IN_PROGRESS', 'COMPLETED'].includes(status),
        active: status === 'PENDING'
      },
      { label: 'Devis', done: quoteDone, active: hasQuote && !hasRO, optional: quoteOptional },
      { label: 'OR', done: hasRO, active: hasRO && status === 'CONFIRMED' },
      { label: 'Intervention', done: status === 'COMPLETED', active: status === 'IN_PROGRESS' },
      { label: 'Facture', done: hasInvoice, active: status === 'COMPLETED' && !hasInvoice && (hasRO || this.canBill()) }
    ];
  }

  getNextAction(): NextAction {
    if (!this.appointment) return { label: 'Aucune action', type: 'none' };

    if (this.appointment.status === 'PENDING') {
      return { label: 'Confirmer le rendez-vous', type: 'status', status: 'CONFIRMED' };
    }
    if (this.appointment.status === 'CONFIRMED') {
      return { label: 'Démarrer l\'intervention', type: 'status', status: 'IN_PROGRESS' };
    }
    if (this.appointment.status === 'IN_PROGRESS') {
      return { label: 'Terminer l\'intervention', type: 'status', status: 'COMPLETED' };
    }
    if (this.canBill()) return { label: 'Facturer et encaisser', type: 'bill' };
    if (this.appointment.status === 'COMPLETED') {
      const hasRO = !!this.appointment.linkedRepairOrderId;
      const hasInvoice = !!this.appointment.linkedInvoiceId;
      if (hasRO && !hasInvoice && this.appointment.linkedRepairOrderId) {
        return { label: 'Facturer depuis l\'OR', type: 'navigate', route: ['/repair-orders', this.appointment.linkedRepairOrderId] };
      }
    }
    return { label: 'Workflow terminé', type: 'none' };
  }

  runNextAction(): void {
    const action = this.getNextAction();
    if (action.type === 'status' && action.status) { this.updateStatus(action.status); return; }
    if (action.type === 'bill') { this.showBilling = true; return; }
    if (action.type === 'quote') { this.createQuote(); return; }
    if (action.type === 'repair-order') { this.createRepairOrder(); return; }
    if (action.type === 'navigate' && action.route) { this.router.navigate(action.route); }
  }

  updateStatus(newStatus: string): void {
    if (!this.appointment) return;
    const garageId = this.authService.getGarageId();
    if (!garageId) return;

    this.appointmentService.updateAppointmentStatus(garageId, this.appointment.id, newStatus).subscribe({
      next: (updated) => { this.appointment = updated; this.toastService.success('Statut mis à jour.'); }
    });
  }

  canBill(): boolean {
    return !!this.appointment && isAppointmentToBill(this.appointment)
      && this.authService.isGarageOwner() && this.moduleService.hasCommercial;
  }

  get canRestoreBilling(): boolean {
    return !!this.appointment?.billingWaived && !this.appointment.linkedInvoiceId && this.authService.isGarageOwner();
  }

  setBillingWaived(waived: boolean): void {
    const garageId = this.authService.getGarageId();
    if (!this.appointment || !garageId) return;
    this.appointmentService.setBillingWaived(garageId, this.appointment.id, waived).subscribe({
      next: (updated) => {
        this.appointment = updated;
        this.toastService.success(waived ? 'Noté : rien à facturer.' : 'Le rendez-vous est de nouveau à facturer.');
      },
      error: (err) => this.toastService.error(err?.error?.message || 'La modification n\'a pas pu être enregistrée.')
    });
  }

  editAppointment(): void {
    if (this.appointment) this.router.navigate(['/appointments', this.appointment.id, 'edit']);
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
        this.showMechanicEdit = false;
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

  async cancelAppointment(): Promise<void> {
    if (!this.appointment) return;
    if (!await this.confirmService.confirm('Annuler ce rendez-vous ?')) return;
    const garageId = this.authService.getGarageId();
    if (!garageId) return;

    this.appointmentService.cancelAppointment(garageId, this.appointment.id).subscribe({
      next: (updated) => { this.appointment = updated; this.toastService.success('Rendez-vous annulé.'); }
    });
  }

  // ── Display helpers ───────────────────────────────────────────────────────

  /** "Mercredi 14 mai · 09h30" */
  formatHeroDate(): string {
    if (!this.appointment) return '';
    const d = new Date(this.appointment.startTime);
    const datePart = d.toLocaleDateString('fr-FR', { weekday: 'long', day: 'numeric', month: 'long' });
    const timePart = d.toLocaleTimeString('fr-FR', { hour: '2-digit', minute: '2-digit' }).replace(':', 'h');
    return `${datePart} · ${timePart}`;
  }

  /** "09h30" */
  formatTimeShort(iso: string): string {
    if (!iso) return '—';
    return new Date(iso).toLocaleTimeString('fr-FR', { hour: '2-digit', minute: '2-digit' }).replace(':', 'h');
  }

  /** "1h30" or "45 min" from minutes */
  formatDuration(minutes: number): string {
    if (!minutes) return '—';
    const h = Math.floor(minutes / 60);
    const m = minutes % 60;
    if (h > 0 && m > 0) return `${h}h${String(m).padStart(2, '0')}`;
    if (h > 0) return `${h}h`;
    return `${m} min`;
  }

  /** Brand and model ("Peugeot 308"), before the plate or serial number */
  getVehicleTitle(): string {
    const info = this.appointment?.vehicleInfo?.trim() || '';
    if (!info) return 'Véhicule';
    const dash = info.indexOf(' - ');
    if (dash > 0) return info.slice(0, dash);
    return info.split(/\s+/).slice(0, 2).join(' ');
  }

  /** Plate or serial number ("AB-123-CD", "n° de série X"), else the remaining words */
  getVehicleSubtitle(): string {
    const info = this.appointment?.vehicleInfo?.trim() || '';
    const dash = info.indexOf(' - ');
    if (dash > 0) return info.slice(dash + 3);
    const words = info.split(/\s+/);
    return words.length > 2 ? words.slice(2).join(' ') : '';
  }

  /** "CR" from "Camille Roux" */
  getClientInitials(): string {
    const name = this.appointment?.clientFullName?.trim() || '';
    const parts = name.split(/\s+/);
    return parts.length >= 2
      ? (parts[0][0] + parts[parts.length - 1][0]).toUpperCase()
      : name.substring(0, 2).toUpperCase() || '?';
  }

  /** "YB" from "Yanis Bencheikh" */
  getMechanicInitials(): string {
    const name = this.appointment?.mechanicFullName?.trim() || '';
    if (!name) return '?';
    const parts = name.split(/\s+/);
    return parts.length >= 2
      ? (parts[0][0] + parts[parts.length - 1][0]).toUpperCase()
      : name.substring(0, 2).toUpperCase();
  }

  /** "avatar-N" tone class for client */
  getClientToneClass(): string {
    const seed = this.appointment?.clientId || this.appointment?.clientFullName || '';
    return `avatar-${avatarTone(seed)}`;
  }

  /** "avatar-N" tone class for mechanic */
  getMechanicToneClass(): string {
    const seed = this.appointment?.mechanicId || this.appointment?.mechanicFullName || '';
    return `avatar-${avatarTone(seed)}`;
  }

  toggleMechanicEdit(): void {
    this.showMechanicEdit = !this.showMechanicEdit;
  }

  canCancel(): boolean {
    return this.appointment?.status !== 'CANCELLED' && this.appointment?.status !== 'COMPLETED';
  }

  hasLinkedDocs(): boolean {
    return !!(
      this.appointment?.linkedQuoteId ||
      this.appointment?.linkedRepairOrderId ||
      this.appointment?.linkedInvoiceId
    );
  }
}
