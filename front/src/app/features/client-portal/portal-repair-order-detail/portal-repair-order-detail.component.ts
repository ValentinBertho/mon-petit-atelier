import { Component, OnInit, inject } from '@angular/core';
import { CommonModule } from '@angular/common';
import { RouterLink, ActivatedRoute } from '@angular/router';
import { ClientPortalService } from '../../../core/services/client-portal.service';
import { SpinnerComponent } from '../../../shared/components/spinner/spinner.component';

@Component({
  selector: 'app-portal-repair-order-detail',
  standalone: true,
  imports: [CommonModule, RouterLink, SpinnerComponent],
  templateUrl: './portal-repair-order-detail.component.html',
  styleUrl: './portal-repair-order-detail.component.scss'
})
export class PortalRepairOrderDetailComponent implements OnInit {
  private portalService = inject(ClientPortalService);
  private route = inject(ActivatedRoute);

  order: any = null;
  loading = true;

  readonly statusLabels: Record<string, string> = {
    DRAFT: 'Brouillon',
    IN_PROGRESS: 'En cours',
    WAITING_PARTS: 'Attente pieces',
    COMPLETED: 'Termine',
    INVOICED: 'Facture',
    CANCELLED: 'Annule'
  };

  ngOnInit(): void {
    const id = this.route.snapshot.paramMap.get('id');
    if (id) {
      this.loadOrder(id);
    }
  }

  loadOrder(id: string): void {
    this.loading = true;
    this.portalService.getRepairOrder(id).subscribe({
      next: (data) => {
        this.order = data;
        this.loading = false;
      },
      error: () => {
        this.loading = false;
      }
    });
  }

  private readonly statusOrder = ['DRAFT', 'IN_PROGRESS', 'WAITING_PARTS', 'COMPLETED', 'INVOICED'];

  isStatusReached(status: string): boolean {
    if (!this.order) return false;
    const current = this.order.status;
    // WAITING_PARTS is a sub-state of IN_PROGRESS for progress purposes
    const normalize = (s: string) => s === 'WAITING_PARTS' ? 'IN_PROGRESS' : s;
    const normalizedOrder = ['DRAFT', 'IN_PROGRESS', 'COMPLETED', 'INVOICED'];
    return normalizedOrder.indexOf(normalize(current)) > normalizedOrder.indexOf(normalize(status));
  }

  downloadPdf(): void {
    const id = this.route.snapshot.paramMap.get('id');
    if (!id) return;

    this.portalService.downloadRepairOrderPdf(id).subscribe({
      next: (blob) => {
        const url = window.URL.createObjectURL(blob);
        const a = document.createElement('a');
        a.href = url;
        a.download = `OR-${this.order.orderNumber}.pdf`;
        document.body.appendChild(a);
        a.click();
        document.body.removeChild(a);
        window.URL.revokeObjectURL(url);
      },
      error: (err) => {
        console.error('Error downloading PDF:', err);
        alert('Erreur lors du téléchargement du PDF');
      }
    });
  }
}
