import { Component, OnInit, HostListener, inject } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { ActivatedRoute, Router, RouterModule } from '@angular/router';
import { ClientPortalService } from '../../../core/services/client-portal.service';
import { AppointmentService } from '../../../core/services/appointment.service';
import { ToastService } from '../../../shared/components/toast/toast.service';
import { TimeSlot } from '../../../core/models/appointment.model';

interface WorkflowStep {
  label: string;
  done: boolean;
  active: boolean;
}

@Component({
  selector: 'app-portal-appointment-detail',
  standalone: true,
  imports: [CommonModule, RouterModule, FormsModule],
  templateUrl: './portal-appointment-detail.component.html',
  styleUrls: ['./portal-appointment-detail.component.scss']
})
export class PortalAppointmentDetailComponent implements OnInit {
  appointment: any = null;
  messages: any[] = [];
  newMessage = '';
  loading = true;
  loadingMessages = false;
  sendingMessage = false;
  error = '';

  // Cancel flow
  showCancelModal = false;
  cancelReason = '';
  cancelling = false;
  cancelError = '';
  cancelSuccess = false;
  suggestedSlots: string[] = [];
  bookingUrl: string | null = null;

  // Déplacer le RDV
  showMoveModal = false;
  moveDays: { date: string; weekday: string; day: string; month: string }[] = [];
  moveDate = '';
  moveSlots: TimeSlot[] = [];
  moveSlotsLoading = false;
  moveSelected: string | null = null;
  moving = false;
  moveError = '';

  private appointmentService = inject(AppointmentService);
  private toast = inject(ToastService);

  constructor(
    private route: ActivatedRoute,
    private router: Router,
    private portalService: ClientPortalService
  ) {}

  @HostListener('document:keydown.escape')
  onEscape(): void {
    if (this.showCancelModal) this.closeCancelModal();
    if (this.showMoveModal) this.closeMoveModal();
  }

  ngOnInit(): void {
    const id = this.route.snapshot.paramMap.get('id');
    if (id) {
      this.loadAppointment(id);
    } else {
      this.error = 'Identifiant de rendez-vous manquant';
      this.loading = false;
    }
  }

  loadAppointment(id: string): void {
    this.loading = true;
    this.error = '';

    this.portalService.getAppointment(id).subscribe({
      next: (data) => {
        this.appointment = data;
        this.loading = false;
        this.loadMessages(id);
      },
      error: () => {
        this.error = 'Erreur lors du chargement du rendez-vous';
        this.loading = false;
      }
    });
  }

  loadMessages(appointmentId: string): void {
    this.loadingMessages = true;
    this.portalService.getAppointmentMessages(appointmentId).subscribe({
      next: (messages) => {
        this.messages = messages;
        this.loadingMessages = false;
        this.markMessagesAsRead(appointmentId);
      },
      error: () => {
        this.loadingMessages = false;
      }
    });
  }

  sendMessage(): void {
    if (!this.newMessage.trim() || !this.appointment) return;

    this.sendingMessage = true;
    this.portalService.sendAppointmentMessage(this.appointment.id, { message: this.newMessage }).subscribe({
      next: (message) => {
        this.messages.push(message);
        this.newMessage = '';
        this.sendingMessage = false;
      },
      error: () => {
        this.sendingMessage = false;
      }
    });
  }

  markMessagesAsRead(appointmentId: string): void {
    this.portalService.markAppointmentMessagesAsRead(appointmentId).subscribe();
  }

  getStatusClass(status: string): string {
    const statusMap: { [key: string]: string } = {
      CONFIRMED: 'status-confirmed',
      PENDING: 'status-pending',
      CANCELLED: 'status-cancelled',
      COMPLETED: 'status-completed',
      IN_PROGRESS: 'status-in-progress'
    };
    return statusMap[status] || 'status-default';
  }

  getStatusLabel(status: string): string {
    const statusLabels: { [key: string]: string } = {
      CONFIRMED: 'Planifié',
      PENDING: 'À confirmer par l\'atelier',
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

    return [
      { label: 'RDV', done: true, active: !hasQuote && !hasRO },
      { label: 'Devis', done: hasQuote || hasRO, active: hasQuote && !hasRO },
      { label: 'OR', done: hasRO, active: hasRO && this.appointment.status !== 'COMPLETED' },
      { label: 'Intervention', done: this.appointment.status === 'COMPLETED', active: this.appointment.status === 'IN_PROGRESS' },
      { label: 'Facture', done: hasInvoice, active: !hasInvoice && this.appointment.status === 'COMPLETED' }
    ];
  }

  backToList(): void {
    this.router.navigate(['/mon-espace/rendez-vous']);
  }

  canCancel(): boolean {
    if (!this.appointment) return false;
    if (['CANCELLED', 'COMPLETED'].includes(this.appointment.status)) return false;
    // Allow cancellation only if appointment is more than 24h away
    const startTime = new Date(this.appointment.startTime);
    const hoursUntil = (startTime.getTime() - Date.now()) / 3_600_000;
    return hoursUntil > 24;
  }

  getCancellationBlockedReason(): string | null {
    if (!this.appointment) return null;
    if (['CANCELLED', 'COMPLETED'].includes(this.appointment.status)) return null;
    const startTime = new Date(this.appointment.startTime);
    const hoursUntil = (startTime.getTime() - Date.now()) / 3_600_000;
    if (hoursUntil <= 24) {
      return 'L\'annulation n\'est plus possible moins de 24h avant le rendez-vous. Contactez directement le garage.';
    }
    return null;
  }

  openCancelModal(): void {
    this.showCancelModal = true;
    this.cancelReason = '';
    this.cancelError = '';
  }

  closeCancelModal(): void {
    this.showCancelModal = false;
  }

  confirmCancel(): void {
    if (!this.appointment) return;
    this.cancelling = true;
    this.cancelError = '';
    this.portalService.cancelAppointment(this.appointment.id, this.cancelReason || undefined).subscribe({
      next: (res) => {
        this.cancelling = false;
        this.cancelSuccess = true;
        this.showCancelModal = false;
        this.appointment.status = 'CANCELLED';
        if (res.suggestedSlots?.length) {
          this.suggestedSlots = res.suggestedSlots;
          this.bookingUrl = res.bookingUrl;
        }
      },
      error: (err) => {
        this.cancelling = false;
        this.cancelError = err?.error?.error || 'Une erreur est survenue lors de l\'annulation.';
      }
    });
  }

  canMove(): boolean {
    return this.canCancel() && ['PENDING', 'CONFIRMED'].includes(this.appointment.status)
      && !!this.appointment.serviceId && !!this.appointment.garageSlug;
  }

  openMoveModal(): void {
    this.showMoveModal = true;
    this.moveError = '';
    this.moveSelected = null;
    this.moveDays = this.buildDays(21);
    this.selectMoveDay(this.moveDays[0].date);
  }

  closeMoveModal(): void {
    this.showMoveModal = false;
  }

  selectMoveDay(date: string): void {
    this.moveDate = date;
    this.moveSelected = null;
    this.moveSlots = [];
    this.moveSlotsLoading = true;
    this.appointmentService.getPublicSlots(this.appointment.garageSlug, date, this.appointment.serviceId).subscribe({
      next: (slots) => {
        const now = new Date();
        const current = this.appointment.startTime?.substring(0, 16);
        this.moveSlots = slots.filter(s => s.available !== false
          && new Date(s.startTime) > now
          && s.startTime.substring(0, 16) !== current);
        this.moveSlotsLoading = false;
      },
      error: () => {
        this.moveSlotsLoading = false;
        this.moveError = 'Impossible de charger les créneaux. Réessayez dans un instant.';
      }
    });
  }

  slotTime(startTime: string): string {
    return startTime.substring(11, 16).replace(':', 'h');
  }

  confirmMove(): void {
    if (!this.moveSelected || !this.appointment) return;
    this.moving = true;
    this.moveError = '';
    this.portalService.rescheduleAppointment(this.appointment.id, this.moveSelected).subscribe({
      next: (res) => {
        this.moving = false;
        this.showMoveModal = false;
        this.appointment.startTime = res.startTime;
        this.appointment.endTime = res.endTime;
        this.appointment.status = res.status;
        this.toast.success(res.status === 'CONFIRMED'
          ? 'Rendez-vous déplacé. Un e-mail de confirmation vous a été envoyé.'
          : 'Rendez-vous déplacé. L\'atelier doit confirmer le nouveau créneau.');
      },
      error: (err) => {
        this.moving = false;
        this.moveError = err?.error?.error || 'Le rendez-vous n\'a pas pu être déplacé.';
        this.toast.error(this.moveError);
        if (err?.status === 409) this.selectMoveDay(this.moveDate);
      }
    });
  }

  private buildDays(count: number): { date: string; weekday: string; day: string; month: string }[] {
    const result = [];
    const d = new Date();
    for (let i = 0; i < count; i++) {
      const iso = `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, '0')}-${String(d.getDate()).padStart(2, '0')}`;
      result.push({
        date: iso,
        weekday: i === 0 ? 'Auj.' : i === 1 ? 'Dem.' : d.toLocaleDateString('fr-FR', { weekday: 'short' }).replace('.', ''),
        day: String(d.getDate()),
        month: d.toLocaleDateString('fr-FR', { month: 'short' }).replace('.', '')
      });
      d.setDate(d.getDate() + 1);
    }
    return result;
  }
}
