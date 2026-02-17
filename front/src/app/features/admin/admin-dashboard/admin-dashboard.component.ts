import { Component, OnInit, inject } from '@angular/core';
import { CommonModule } from '@angular/common';
import { RouterLink } from '@angular/router';
import { AdminService } from '../../../core/services/admin.service';
import { CardComponent, SpinnerComponent } from '../../../shared/components';
import { WorkshopRequestService } from '../../../core/services/workshop-request.service';

interface DashboardStats {
  totalGarages: number;
  activeGarages: number;
  totalUsers: number;
  recentGarages: any[];
  recentUsers: any[];
}

@Component({
  selector: 'app-admin-dashboard',
  standalone: true,
  imports: [CommonModule, RouterLink, CardComponent, SpinnerComponent],
  templateUrl: './admin-dashboard.component.html',
  styleUrl: './admin-dashboard.component.scss'
})
export class AdminDashboardComponent implements OnInit {
  private adminService = inject(AdminService);
  private workshopRequestService = inject(WorkshopRequestService);

  workshopRequests: any[] = [];

  stats: DashboardStats = {
    totalGarages: 0,
    activeGarages: 0,
    totalUsers: 0,
    recentGarages: [],
    recentUsers: []
  };
  loading = true;

  ngOnInit(): void {
    this.loadDashboardData();
  }

  loadDashboardData(): void {
    this.loading = true;

    // Load garages
    this.adminService.getGarages().subscribe({
      next: (garages) => {
        this.stats.totalGarages = garages.length;
        this.stats.activeGarages = garages.filter(g => g.active).length;
        this.stats.recentGarages = garages
          .sort((a, b) => new Date(b.createdAt).getTime() - new Date(a.createdAt).getTime())
          .slice(0, 5);
      }
    });

    this.workshopRequestService.list().subscribe({
      next: (requests) => this.workshopRequests = requests.slice(0, 8),
      error: () => this.workshopRequests = []
    });

    // Load users
    this.adminService.getUsers().subscribe({
      next: (users) => {
        this.stats.totalUsers = users.length;
        this.stats.recentUsers = users
          .sort((a, b) => new Date(b.createdAt).getTime() - new Date(a.createdAt).getTime())
          .slice(0, 5);
        this.loading = false;
      },
      error: () => {
        this.loading = false;
      }
    });
  }



  updateRequestStatus(id: string, status: 'APPROVED' | 'REJECTED'): void {
    this.workshopRequestService.updateStatus(id, status).subscribe({
      next: () => {
        this.workshopRequests = this.workshopRequests.map(r => r.id === id ? { ...r, status } : r);
      }
    });
  }

  formatDate(dateStr: string): string {
    if (!dateStr) return '-';
    return new Date(dateStr).toLocaleDateString('fr-FR', {
      day: '2-digit',
      month: '2-digit',
      year: 'numeric'
    });
  }

  getRoleLabel(role: string): string {
    const labels: Record<string, string> = {
      'ADMIN': 'Administrateur',
      'GARAGE_OWNER': 'Propriétaire',
      'MECHANIC': 'Mécanicien',
      'CLIENT': 'Client'
    };
    return labels[role] || role;
  }
}
