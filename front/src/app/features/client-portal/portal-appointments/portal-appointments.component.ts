import { Component, OnInit, inject } from '@angular/core';
import { CommonModule } from '@angular/common';
import { Router, RouterLink } from '@angular/router';
import { FormsModule } from '@angular/forms';
import { ClientPortalService } from '../../../core/services/client-portal.service';

interface StatusTab {
  label: string;
  value: string;
}

@Component({
  selector: 'app-portal-appointments',
  standalone: true,
  imports: [CommonModule, RouterLink, FormsModule],
  templateUrl: './portal-appointments.component.html',
  styleUrl: './portal-appointments.component.scss'
})
export class PortalAppointmentsComponent implements OnInit {
  private portalService = inject(ClientPortalService);
  private router = inject(Router);
  appointments: any[] = [];
  loading = true;
  activeFilter = 'ALL';
  searchQuery = '';

  statusTabs: StatusTab[] = [
    { label: 'Tous', value: 'ALL' },
    { label: 'À venir', value: 'PENDING,CONFIRMED' },
    { label: 'Confirmé', value: 'CONFIRMED' },
    { label: 'En cours', value: 'IN_PROGRESS' },
    { label: 'Terminé', value: 'COMPLETED' }
  ];

  readonly statusLabels: Record<string, string> = {
    PENDING: 'À confirmer', CONFIRMED: 'Confirmé', IN_PROGRESS: 'En cours',
    COMPLETED: 'Terminé', CANCELLED: 'Annulé', NO_SHOW: 'Absent'
  };

  ngOnInit(): void {
    this.portalService.getAppointments().subscribe({
      next: (a) => { this.appointments = a; this.loading = false; },
      error: () => { this.loading = false; }
    });
  }

  get filteredAppointments(): any[] {
    let result = this.appointments;
    if (this.activeFilter !== 'ALL') {
      const statuses = this.activeFilter.split(',');
      result = result.filter(apt => statuses.includes(apt.status));
    }
    if (this.searchQuery.trim()) {
      const query = this.searchQuery.toLowerCase().trim();
      result = result.filter(apt =>
        apt.serviceName?.toLowerCase().includes(query) ||
        apt.vehicleInfo?.toLowerCase().includes(query) ||
        apt.clientNotes?.toLowerCase().includes(query)
      );
    }
    return result;
  }

  setFilter(status: string): void {
    this.activeFilter = status;
  }

  getFilterCount(status: string): number {
    if (status === 'ALL') return this.appointments.length;
    const statuses = status.split(',');
    return this.appointments.filter(apt => statuses.includes(apt.status)).length;
  }

  getStatusBadgeClass(status: string): string {
    return 'badge badge-' + status.toLowerCase().replace('_', '-');
  }

  viewAppointment(id: string): void {
    this.router.navigate(['/mon-espace/rendez-vous', id]);
  }
}
