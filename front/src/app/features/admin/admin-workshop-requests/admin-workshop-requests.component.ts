import { StatusLabelPipe } from '../../../shared/pipes/status-label.pipe';
import { Component, OnInit, inject } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { WorkshopRequestService } from '../../../core/services/workshop-request.service';
import { ToastService } from '../../../shared/components/toast/toast.service';
import { CardComponent, SpinnerComponent } from '../../../shared/components';

@Component({
  selector: 'app-admin-workshop-requests',
  standalone: true,
  imports: [CommonModule, FormsModule, RouterLink, CardComponent, SpinnerComponent, StatusLabelPipe],
  templateUrl: './admin-workshop-requests.component.html',
  styleUrl: './admin-workshop-requests.component.scss'
})
export class AdminWorkshopRequestsComponent implements OnInit {
  private workshopRequestService = inject(WorkshopRequestService);
  private toast = inject(ToastService);

  requests: any[] = [];
  loading = true;
  statusFilter: 'ALL' | 'PENDING' | 'APPROVED' | 'REJECTED' = 'ALL';

  ngOnInit(): void {
    this.load();
  }

  load(): void {
    this.loading = true;
    const filter = this.statusFilter === 'ALL' ? undefined : this.statusFilter;
    this.workshopRequestService.list(filter).subscribe({
      next: (requests) => {
        this.requests = requests;
        this.loading = false;
      },
      error: () => {
        this.requests = [];
        this.loading = false;
      }
    });
  }

  setStatusFilter(filter: 'ALL' | 'PENDING' | 'APPROVED' | 'REJECTED'): void {
    this.statusFilter = filter;
    this.load();
  }

  updateStatus(id: string, status: 'APPROVED' | 'REJECTED'): void {
    this.workshopRequestService.updateStatus(id, status).subscribe({
      next: (response) => {
        this.requests = this.requests.map(r => r.id === id ? { ...r, status } : r);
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

  garageTypeLabel(type: string | undefined): string {
    switch (type) {
      case 'CYCLE': return 'Atelier vélo';
      case 'MOTO': return 'Atelier moto';
      case 'MULTI': return 'Auto et vélo';
      default: return 'Garage auto';
    }
  }

  formatDate(value: string): string {
    if (!value) return '-';
    return new Date(value).toLocaleString('fr-FR');
  }
}
