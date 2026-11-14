import { StatusLabelPipe } from '../../../shared/pipes/status-label.pipe';
import { Component, OnInit, inject, HostListener } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { AdminService } from '../../../core/services/admin.service';
import { CardComponent, SpinnerComponent } from '../../../shared/components';
import { WorkshopRequestService } from '../../../core/services/workshop-request.service';
import { ToastService } from '../../../shared/components/toast/toast.service';
import { forkJoin, of } from 'rxjs';
import { catchError } from 'rxjs/operators';
import { environment } from '../../../../environments/environment';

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
  imports: [CommonModule, RouterLink, CardComponent, SpinnerComponent, FormsModule, StatusLabelPipe],
  templateUrl: './admin-dashboard.component.html',
  styleUrl: './admin-dashboard.component.scss'
})
export class AdminDashboardComponent implements OnInit {
  private adminService = inject(AdminService);
  private workshopRequestService = inject(WorkshopRequestService);
  private toast = inject(ToastService);

  workshopRequests: any[] = [];

  // RAZ
  showResetConfirm = false;
  resetLoading = false;
  resetSuccess = false;
  resetError = '';
  resetPassword = '';

  stats: DashboardStats = {
    totalGarages: 0,
    activeGarages: 0,
    totalUsers: 0,
    recentGarages: [],
    recentUsers: []
  };

  platformStats: any = null;
  healthStatus: any = null;
  systemInfo: any = null;
  recentLogs: any[] = [];
  loading = true;
  healthLoading = true;
  readonly appVersion = environment.appVersion || 'dev';

  @HostListener('document:keydown.escape')
  onEscape(): void {
    if (this.showResetConfirm) this.cancelReset();
  }

  ngOnInit(): void {
    this.loadDashboardData();
    this.loadHealthData();
  }

  loadDashboardData(): void {
    this.loading = true;

    forkJoin({
      garages: this.adminService.getGarages().pipe(catchError(() => of([]))),
      users: this.adminService.getUsers().pipe(catchError(() => of([]))),
      workshopRequests: this.workshopRequestService.list().pipe(catchError(() => of([]))),
      platformStats: this.adminService.getPlatformStats().pipe(catchError(() => of(null)))
    }).subscribe({
      next: ({ garages, users, workshopRequests, platformStats }) => {
        this.stats.totalGarages = garages.length;
        this.stats.activeGarages = garages.filter((g: any) => g.active).length;
        this.stats.recentGarages = [...garages]
          .sort((a: any, b: any) => new Date(b.createdAt).getTime() - new Date(a.createdAt).getTime())
          .slice(0, 5);

        this.stats.totalUsers = users.length;
        this.stats.recentUsers = [...users]
          .sort((a: any, b: any) => new Date(b.createdAt).getTime() - new Date(a.createdAt).getTime())
          .slice(0, 5);

        this.workshopRequests = workshopRequests.slice(0, 8);
        this.platformStats = platformStats;
        this.recentLogs = platformStats?.recentAuditLogs || [];
        this.loading = false;
      },
      error: () => { this.loading = false; }
    });
  }

  loadHealthData(): void {
    this.healthLoading = true;
    forkJoin({
      health: this.adminService.getHealth().pipe(catchError(() => of(null))),
      info: this.adminService.getSystemInfo().pipe(catchError(() => of(null)))
    }).subscribe({
      next: ({ health, info }) => {
        this.healthStatus = health;
        this.systemInfo = info;
        this.healthLoading = false;
      },
      error: () => { this.healthLoading = false; }
    });
  }

  updateRequestStatus(id: string, status: 'APPROVED' | 'REJECTED'): void {
    this.workshopRequestService.updateStatus(id, status).subscribe({
      next: (response) => {
        this.workshopRequests = this.workshopRequests.map(r => r.id === id ? { ...r, status } : r);
        if (status === 'REJECTED') {
          this.toast.success('Demande refusée.');
        } else if (response?.firstConnectionEmailSent) {
          this.toast.success('Atelier ouvert. Le gérant a reçu l\'e-mail pour choisir son mot de passe.');
        } else {
          this.toast.warning('Atelier ouvert, mais l\'e-mail de bienvenue n\'est pas parti. Le gérant peut passer par « Mot de passe oublié ».', 8000);
        }
      },
      error: (err) => {
        this.toast.error(err?.error?.message || 'La demande n\'a pas pu être mise à jour.', 8000);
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

  formatDateTime(dateStr: string): string {
    if (!dateStr) return '-';
    return new Date(dateStr).toLocaleString('fr-FR', {
      day: '2-digit', month: '2-digit',
      hour: '2-digit', minute: '2-digit'
    });
  }

  getRoleLabel(role: string): string {
    const labels: Record<string, string> = {
      'ADMIN': 'Administrateur',
      'GARAGE_OWNER': 'Gérant',
      'MECHANIC': 'Mécanicien',
      'CLIENT': 'Client'
    };
    return labels[role] || role;
  }

  getHealthStatusClass(status: string): string {
    if (!status) return 'health-unknown';
    return status === 'UP' ? 'health-up' : 'health-down';
  }

  getActionBadgeClass(action: string): string {
    if (!action) return 'badge-secondary';
    const a = action.toUpperCase();
    if (a.includes('FAILED') || a.includes('DELETE') || a.includes('ERROR')) return 'badge-danger';
    if (a.includes('LOGIN') || a.includes('CREATE') || a.includes('REGISTER')) return 'badge-success';
    if (a.includes('UPDATE') || a.includes('CHANGE')) return 'badge-warning';
    return 'badge-secondary';
  }

  get dbStatus(): string {
    return this.healthStatus?.components?.db?.status || this.healthStatus?.status || '?';
  }

  get diskStatus(): string {
    return this.healthStatus?.components?.diskSpace?.status || '?';
  }

  openResetConfirm(): void {
    this.showResetConfirm = true;
    this.resetSuccess = false;
    this.resetError = '';
    this.resetPassword = '';
  }

  cancelReset(): void {
    this.showResetConfirm = false;
    this.resetPassword = '';
  }

  confirmReset(): void {
    if (!this.resetPassword) {
      this.resetError = 'Veuillez saisir le mot de passe de confirmation.';
      return;
    }
    this.resetLoading = true;
    this.resetError = '';
    this.adminService.resetDatabase(this.resetPassword).subscribe({
      next: () => {
        this.resetLoading = false;
        this.showResetConfirm = false;
        this.resetPassword = '';
        this.resetSuccess = true;
        // Recharger les stats après quelques secondes
        setTimeout(() => {
          this.resetSuccess = false;
          this.loadDashboardData();
        }, 3000);
      },
      error: (err: any) => {
        this.resetLoading = false;
        this.resetError = err?.error?.message || 'Erreur lors de la réinitialisation.';
      }
    });
  }
}
