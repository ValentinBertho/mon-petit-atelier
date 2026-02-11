import { Component, OnInit } from '@angular/core';
import { CommonModule } from '@angular/common';
import { ActivatedRoute, Router, RouterModule } from '@angular/router';
import { ClientPortalService } from '../../../core/services/client-portal.service';

@Component({
  selector: 'app-portal-appointment-detail',
  standalone: true,
  imports: [CommonModule, RouterModule],
  templateUrl: './portal-appointment-detail.component.html',
  styleUrls: ['./portal-appointment-detail.component.scss']
})
export class PortalAppointmentDetailComponent implements OnInit {
  appointment: any = null;
  loading = true;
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

  backToList(): void {
    this.router.navigate(['/mon-espace/rendez-vous']);
  }
}
