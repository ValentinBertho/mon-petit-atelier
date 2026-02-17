import { Component, OnInit } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { ActivatedRoute, Router, RouterModule } from '@angular/router';
import { AppointmentService } from '../../../core/services/appointment.service';
import { QuoteService } from '../../../core/services/quote.service';
import { RepairOrderService } from '../../../core/services/repair-order.service';
import { AuthService } from '../../../core/services/auth.service';
import { Appointment } from '../../../core/models/appointment.model';
import { SpinnerComponent } from '../../../shared/components/spinner/spinner.component';
import { BadgeComponent } from '../../../shared/components/badge/badge.component';

@Component({
  selector: 'app-appointment-detail',
  standalone: true,
  imports: [CommonModule, RouterModule, FormsModule, SpinnerComponent, BadgeComponent],
  templateUrl: './appointment-detail.component.html',
  styleUrls: ['./appointment-detail.component.scss']
})
export class AppointmentDetailComponent implements OnInit {
  appointment: Appointment | null = null;
  messages: any[] = [];
  newMessage = '';
  loading = true;
  loadingMessages = false;
  sendingMessage = false;
  error = '';
  creatingQuote = false;
  creatingRO = false;

  constructor(
    private route: ActivatedRoute,
    private router: Router,
    private appointmentService: AppointmentService,
    private quoteService: QuoteService,
    private repairOrderService: RepairOrderService,
    private authService: AuthService
  ) {}

  ngOnInit(): void {
    const id = this.route.snapshot.paramMap.get('id');
    const garageId = this.authService.getGarageId();

    if (id && garageId) {
      this.loadAppointment(garageId, id);
    } else {
      this.error = 'Identifiant de rendez-vous ou garage manquant';
      this.loading = false;
    }
  }

  loadAppointment(garageId: string, id: string): void {
    this.loading = true;
    this.error = '';

    this.appointmentService.getAppointment(garageId, id).subscribe({
      next: (data) => {
        this.appointment = data;
        this.loading = false;
        this.loadMessages(garageId, id);
      },
      error: (err) => {
        this.error = 'Erreur lors du chargement du rendez-vous';
        this.loading = false;
        console.error('Error loading appointment:', err);
      }
    });
  }

  loadMessages(garageId: string, appointmentId: string): void {
    this.loadingMessages = true;
    this.appointmentService.getAppointmentMessages(garageId, appointmentId).subscribe({
      next: (messages) => {
        this.messages = messages;
        this.loadingMessages = false;
        this.markMessagesAsRead(garageId, appointmentId);
      },
      error: (err) => {
        console.error('Error loading messages:', err);
        this.loadingMessages = false;
      }
    });
  }

  sendMessage(): void {
    if (!this.newMessage.trim() || !this.appointment) return;

    const garageId = this.authService.getGarageId();
    if (!garageId) return;

    this.sendingMessage = true;
    this.appointmentService.sendAppointmentMessage(garageId, this.appointment.id, { message: this.newMessage }).subscribe({
      next: (message) => {
        this.messages.push(message);
        this.newMessage = '';
        this.sendingMessage = false;
      },
      error: (err) => {
        console.error('Error sending message:', err);
        alert('Erreur lors de l\'envoi du message');
        this.sendingMessage = false;
      }
    });
  }

  markMessagesAsRead(garageId: string, appointmentId: string): void {
    this.appointmentService.markAppointmentMessagesAsRead(garageId, appointmentId).subscribe({
      next: () => {},
      error: (err) => console.error('Error marking messages as read:', err)
    });
  }

  getStatusClass(status: string): string {
    const statusMap: { [key: string]: string } = {
      'CONFIRMED': 'status-confirmed',
      'PENDING': 'status-pending',
      'CANCELLED': 'status-cancelled',
      'COMPLETED': 'status-completed',
      'IN_PROGRESS': 'status-in-progress'
    };
    return statusMap[status] || 'status-default';
  }

  getStatusLabel(status: string): string {
    const statusLabels: { [key: string]: string } = {
      'CONFIRMED': 'Confirmé',
      'PENDING': 'En attente',
      'CANCELLED': 'Annulé',
      'COMPLETED': 'Terminé',
      'IN_PROGRESS': 'En cours'
    };
    return statusLabels[status] || status;
  }

  updateStatus(newStatus: string): void {
    if (!this.appointment) return;

    const garageId = this.authService.getGarageId();
    if (!garageId) return;

    this.appointmentService.updateAppointmentStatus(garageId, this.appointment.id, newStatus).subscribe({
      next: (updated) => {
        this.appointment = updated;
      },
      error: (err) => {
        console.error('Error updating status:', err);
        alert('Erreur lors de la mise à jour du statut');
      }
    });
  }

  editAppointment(): void {
    if (this.appointment) {
      this.router.navigate(['/appointments/edit', this.appointment.id]);
    }
  }

  deleteAppointment(): void {
    if (!this.appointment) return;

    if (confirm('Êtes-vous sûr de vouloir supprimer ce rendez-vous ?')) {
      const garageId = this.authService.getGarageId();
      if (!garageId) return;

      this.appointmentService.deleteAppointment(garageId, this.appointment.id).subscribe({
        next: () => {
          this.router.navigate(['/appointments']);
        },
        error: (err) => {
          console.error('Error deleting appointment:', err);
          alert('Erreur lors de la suppression du rendez-vous');
        }
      });
    }
  }

  navigateToClient(clientName: string): void {
    // Note: Il faudrait avoir le clientId pour naviguer proprement
    this.router.navigate(['/clients']);
  }

  navigateToRepairOrder(): void {
    if (this.appointment?.linkedRepairOrderId) {
      this.router.navigate(['/repair-orders', this.appointment.linkedRepairOrderId]);
    }
  }

  createQuote(): void {
    if (!this.appointment) return;

    const garageId = this.authService.getGarageId();
    if (!garageId) return;

    this.creatingQuote = true;
    this.quoteService.createFromAppointment(garageId, this.appointment.id).subscribe({
      next: (quote) => {
        this.creatingQuote = false;
        this.router.navigate(['/quotes', quote.id]);
      },
      error: (err) => {
        this.creatingQuote = false;
        console.error('Error creating quote:', err);
        alert('Erreur lors de la création du devis');
      }
    });
  }

  createRepairOrder(): void {
    if (!this.appointment) return;

    const garageId = this.authService.getGarageId();
    if (!garageId) return;

    this.creatingRO = true;
    this.repairOrderService.createFromAppointment(garageId, this.appointment.id).subscribe({
      next: (order) => {
        this.creatingRO = false;
        this.appointment!.linkedRepairOrderId = order.id;
        this.appointment!.linkedRepairOrderNumber = order.orderNumber;
        this.router.navigate(['/repair-orders', order.id]);
      },
      error: (err) => {
        this.creatingRO = false;
        console.error('Error creating repair order:', err);
        alert('Erreur lors de la création de l\'ordre de réparation');
      }
    });
  }
}
