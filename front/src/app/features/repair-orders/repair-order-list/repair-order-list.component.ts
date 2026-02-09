import { Component, OnInit, inject } from '@angular/core';
import { CommonModule } from '@angular/common';
import { RouterLink } from '@angular/router';
import { RepairOrderService } from '../../../core/services/repair-order.service';
import { AuthService } from '../../../core/services/auth.service';
import { RepairOrder } from '../../../core/models/repair-order.model';

@Component({
  selector: 'app-repair-order-list',
  standalone: true,
  imports: [CommonModule, RouterLink],
  templateUrl: './repair-order-list.component.html',
  styleUrl: './repair-order-list.component.scss'
})
export class RepairOrderListComponent implements OnInit {
  private repairOrderService = inject(RepairOrderService);
  private authService = inject(AuthService);

  repairOrders: RepairOrder[] = [];
  loading = true;
  page = 0;
  size = 20;
  totalPages = 0;

  ngOnInit(): void {
    this.loadRepairOrders();
  }

  loadRepairOrders(): void {
    const garageId = this.authService.getGarageId();
    if (!garageId) return;

    this.loading = true;
    this.repairOrderService.getRepairOrders(garageId, this.page, this.size).subscribe({
      next: (data) => {
        this.repairOrders = data.content || [];
        this.totalPages = data.totalPages || 0;
        this.loading = false;
      },
      error: () => {
        this.loading = false;
      }
    });
  }

  goToPage(p: number): void {
    this.page = p;
    this.loadRepairOrders();
  }

  getStatusBadgeClass(status: string): string {
    return 'badge badge-' + status.toLowerCase().replace('_', '-');
  }

  updateStatus(id: string, status: string): void {
    const garageId = this.authService.getGarageId();
    if (!garageId) return;

    this.repairOrderService.updateStatus(garageId, id, status).subscribe({
      next: () => this.loadRepairOrders()
    });
  }

  deleteRepairOrder(id: string): void {
    if (!confirm('Supprimer cet ordre de reparation ?')) return;
    const garageId = this.authService.getGarageId();
    if (!garageId) return;

    this.repairOrderService.deleteRepairOrder(garageId, id).subscribe({
      next: () => this.loadRepairOrders()
    });
  }
}
