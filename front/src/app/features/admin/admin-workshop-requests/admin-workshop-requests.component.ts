import { StatusLabelPipe } from '../../../shared/pipes/status-label.pipe';
import { Component, OnInit, inject } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { WorkshopRequestService } from '../../../core/services/workshop-request.service';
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
      next: () => {
        this.requests = this.requests.map(r => r.id === id ? { ...r, status } : r);
      }
    });
  }

  formatDate(value: string): string {
    if (!value) return '-';
    return new Date(value).toLocaleString('fr-FR');
  }
}
