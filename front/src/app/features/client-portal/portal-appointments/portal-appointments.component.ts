import { Component, OnInit, inject } from '@angular/core';
import { CommonModule } from '@angular/common';
import { ClientPortalService } from '../../../core/services/client-portal.service';

@Component({
  selector: 'app-portal-appointments',
  standalone: true,
  imports: [CommonModule],
  templateUrl: './portal-appointments.component.html',
  styleUrl: './portal-appointments.component.scss'
})
export class PortalAppointmentsComponent implements OnInit {
  private portalService = inject(ClientPortalService);
  appointments: any[] = [];
  loading = true;

  readonly statusLabels: Record<string, string> = {
    PENDING: 'En attente', CONFIRMED: 'Confirme', IN_PROGRESS: 'En cours',
    COMPLETED: 'Termine', CANCELLED: 'Annule', NO_SHOW: 'Absent'
  };

  ngOnInit(): void {
    this.portalService.getAppointments().subscribe({
      next: (a) => { this.appointments = a; this.loading = false; },
      error: () => { this.loading = false; }
    });
  }
}
