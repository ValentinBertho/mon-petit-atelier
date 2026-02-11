import { Component, OnInit, inject } from '@angular/core';
import { CommonModule } from '@angular/common';
import { ClientPortalService } from '../../../core/services/client-portal.service';
import { VehicleLabelService, VehicleType } from '../../../core/services/vehicle-label.service';

@Component({
  selector: 'app-portal-vehicles',
  standalone: true,
  imports: [CommonModule],
  templateUrl: './portal-vehicles.component.html',
  styleUrl: './portal-vehicles.component.scss'
})
export class PortalVehiclesComponent implements OnInit {
  private portalService = inject(ClientPortalService);
  labelService = inject(VehicleLabelService);
  vehicles: any[] = [];
  loading = true;

  ngOnInit(): void {
    this.portalService.getVehicles().subscribe({
      next: (v) => { this.vehicles = v; this.loading = false; },
      error: () => { this.loading = false; }
    });
  }

  getVehicleIcon(type: string): string {
    return this.labelService.getIcon((type || 'AUTO') as VehicleType);
  }

  getRegistrationLabel(type: string): string {
    return this.labelService.getRegistrationLabel((type || 'AUTO') as VehicleType);
  }
}
