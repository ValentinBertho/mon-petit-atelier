import { Component, OnInit, OnDestroy, inject, HostListener } from '@angular/core';
import { CommonModule } from '@angular/common';
import { RouterLink, Router } from '@angular/router';
import { FormsModule } from '@angular/forms';
import { RepairOrderService } from '../../../core/services/repair-order.service';
import { AuthService } from '../../../core/services/auth.service';
import { RepairOrder } from '../../../core/models/repair-order.model';
import { BadgeComponent, SpinnerComponent, CardComponent } from '../../../shared/components';
import { ToastService } from '../../../shared/components/toast/toast.service';

interface StatusTab {
  label: string;
  value: string;
}

@Component({
  selector: 'app-repair-order-list',
  standalone: true,
  imports: [CommonModule, RouterLink, FormsModule, BadgeComponent, SpinnerComponent, CardComponent],
  templateUrl: './repair-order-list.component.html',
  styleUrl: './repair-order-list.component.scss'
})
export class RepairOrderListComponent implements OnInit, OnDestroy {
  private repairOrderService = inject(RepairOrderService);

  get offlineCopyAt(): Date | null {
    return this.repairOrderService.offlineCopyAt;
  }
  private authService = inject(AuthService);
  private toastService = inject(ToastService);
  private router = inject(Router);

  repairOrders: RepairOrder[] = [];
  loading = true;
  page = 0;
  size = 20;
  totalPages = 0;
  totalElements = 0;
  activeFilter = 'ALL';
  searchQuery = '';

  // ── CRM split-view ────────────────────────────────────────────────────────
  selectedOrder: RepairOrder | null = null;
  isDesktop = false;

  statusTabs: StatusTab[] = [
    { label: 'Tous', value: 'ALL' },
    { label: 'En attente', value: 'PENDING' },
    { label: 'En cours', value: 'IN_PROGRESS' },
    { label: 'Pièces attendues', value: 'WAITING_PARTS' },
    { label: 'Terminé', value: 'COMPLETED' },
    { label: 'Facturé', value: 'INVOICED' },
    { label: 'Annulé', value: 'CANCELLED' }
  ];

  readonly statusLabels: Record<string, string> = {
    DRAFT: 'Brouillon',
    PENDING: 'En attente',
    IN_PROGRESS: 'En cours',
    WAITING_PARTS: 'Pièces attendues',
    COMPLETED: 'Terminé',
    INVOICED: 'Facturé',
    CANCELLED: 'Annulé'
  };

  ngOnInit(): void {
    this.checkViewport();
    this.loadRepairOrders();
  }

  ngOnDestroy(): void {}

  @HostListener('window:resize')
  checkViewport(): void {
    this.isDesktop = window.innerWidth >= 1024;
    if (!this.isDesktop) this.selectedOrder = null;
  }

  selectOrder(ro: RepairOrder): void {
    if (!this.isDesktop) {
      this.router.navigate(['/repair-orders', ro.id]);
      return;
    }
    this.selectedOrder = this.selectedOrder?.id === ro.id ? null : ro;
  }

  closeRail(): void {
    this.selectedOrder = null;
  }

  loadRepairOrders(): void {
    const garageId = this.authService.getGarageId();
    if (!garageId) return;

    this.loading = true;
    this.repairOrderService.getRepairOrders(garageId, this.page, this.size).subscribe({
      next: (data) => {
        this.repairOrders = data.content || [];
        this.totalPages = data.totalPages || 0;
        this.totalElements = data.totalElements || 0;
        this.loading = false;
      },
      error: () => {
        this.loading = false;
      }
    });
  }

  get filteredOrders(): RepairOrder[] {
    let result = this.repairOrders;
    if (this.activeFilter === 'ALL') {
      result = result.filter(ro => ro.status !== 'CANCELLED');
    } else {
      result = result.filter(ro => ro.status === this.activeFilter);
    }
    if (this.searchQuery.trim()) {
      const q = this.searchQuery.toLowerCase().trim();
      result = result.filter(ro =>
        ro.orderNumber?.toLowerCase().includes(q) ||
        ro.clientFullName?.toLowerCase().includes(q) ||
        ro.vehicleInfo?.toLowerCase().includes(q)
      );
    }
    return result;
  }

  setFilter(status: string): void {
    this.activeFilter = status;
  }

  /** Même périmètre que l'onglet « Tous » (annulés exclus) quand toute la liste tient sur une page. */
  get headerCount(): number {
    return this.totalPages <= 1 ? this.getFilterCount('ALL') : this.totalElements;
  }

  getFilterCount(status: string): number {
    if (status === 'ALL') return this.repairOrders.filter(ro => ro.status !== 'CANCELLED').length;
    return this.repairOrders.filter(ro => ro.status === status).length;
  }

  goToPage(p: number): void {
    if (p < 0 || p >= this.totalPages) return;
    this.page = p;
    this.loadRepairOrders();
  }

  get pages(): number[] {
    const result: number[] = [];
    const start = Math.max(0, this.page - 2);
    const end = Math.min(this.totalPages - 1, this.page + 2);
    for (let i = start; i <= end; i++) {
      result.push(i);
    }
    return result;
  }

  getStatusBadgeClass(status: string): string {
    return 'badge badge-' + status;
  }

  getStatusLabel(status: string): string {
    return this.statusLabels[status] || status;
  }

  updateStatus(id: string, status: string, event: Event): void {
    event.stopPropagation();
    const garageId = this.authService.getGarageId();
    if (!garageId) return;

    const statusMessages: Record<string, string> = {
      'IN_PROGRESS': 'OR démarré',
      'COMPLETED': 'OR terminé',
      'WAITING_PARTS': 'OR en attente de pièces',
      'CANCELLED': 'OR annulé',
      'INVOICED': 'OR facturé'
    };

    this.repairOrderService.updateStatus(garageId, id, status).subscribe({
      next: () => {
        this.toastService.success(statusMessages[status] || 'Statut mis à jour');
        this.loadRepairOrders();
      },
      error: () => {
        this.toastService.error('Erreur lors de la mise à jour du statut');
      }
    });
  }
}
