import { Component, OnInit } from '@angular/core';
import { CommonModule } from '@angular/common';
import { ActivatedRoute, Router, RouterModule } from '@angular/router';
import { AppointmentService } from '../../../core/services/appointment.service';
import { AuthService } from '../../../core/services/auth.service';
import { Appointment } from '../../../core/models/appointment.model';

@Component({
  selector: 'app-appointment-detail',
  standalone: true,
  imports: [CommonModule, RouterModule],
  templateUrl: './appointment-detail.component.html',
  styleUrls: ['./appointment-detail.component.scss']
})
export class AppointmentDetailComponent implements OnInit {
  appointment: Appointment | null = null;
  loading = true;
  error = '';

  constructor(
    private route: ActivatedRoute,
    private router: Router,
    private appointmentService: AppointmentService,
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
      },
      error: (err) => {
        this.error = 'Erreur lors du chargement du rendez-vous';
        this.loading = false;
        console.error('Error loading appointment:', err);
      }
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
}
