import { Component, OnInit } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { ActivatedRoute, Router, RouterModule } from '@angular/router';
import { ClientPortalService } from '../../../core/services/client-portal.service';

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

  constructor(
    private route: ActivatedRoute,
    private router: Router,
    private portalService: ClientPortalService
  ) {}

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
      error: (err) => {
        this.error = 'Erreur lors du chargement du rendez-vous';
        this.loading = false;
        console.error('Error loading appointment:', err);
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
      error: (err) => {
        console.error('Error loading messages:', err);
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
      error: (err) => {
        console.error('Error sending message:', err);
        alert('Erreur lors de l\'envoi du message');
        this.sendingMessage = false;
      }
    });
  }

  markMessagesAsRead(appointmentId: string): void {
    this.portalService.markAppointmentMessagesAsRead(appointmentId).subscribe({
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

  backToList(): void {
    this.router.navigate(['/mon-espace/rendez-vous']);
  }
}
