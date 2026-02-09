import { Component, OnInit, inject } from '@angular/core';
import { CommonModule } from '@angular/common';
import { ActivatedRoute, RouterLink } from '@angular/router';
import { RepairOrderService } from '../../../core/services/repair-order.service';
import { AuthService } from '../../../core/services/auth.service';
import { RepairOrder } from '../../../core/models/repair-order.model';

@Component({
  selector: 'app-repair-order-detail',
  standalone: true,
  imports: [CommonModule, RouterLink],
  templateUrl: './repair-order-detail.component.html',
  styleUrl: './repair-order-detail.component.scss'
})
export class RepairOrderDetailComponent implements OnInit {
  private route = inject(ActivatedRoute);
  private repairOrderService = inject(RepairOrderService);
  private authService = inject(AuthService);

  repairOrder: RepairOrder | null = null;
  loading = true;

  ngOnInit(): void {
    const id = this.route.snapshot.paramMap.get('id');
    const garageId = this.authService.getGarageId();
    if (!id || !garageId) return;

    this.repairOrderService.getRepairOrder(garageId, id).subscribe({
      next: (ro) => {
        this.repairOrder = ro;
        this.loading = false;
      },
      error: () => {
        this.loading = false;
      }
    });
  }

  getStatusBadgeClass(status: string): string {
    return 'badge badge-' + status.toLowerCase().replace('_', '-');
  }

  updateStatus(status: string): void {
    if (!this.repairOrder) return;
    const garageId = this.authService.getGarageId();
    if (!garageId) return;

    this.repairOrderService.updateStatus(garageId, this.repairOrder.id, status).subscribe({
      next: (updated) => {
        this.repairOrder = updated;
      }
    });
  }
}
