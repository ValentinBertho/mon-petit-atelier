import { Component, OnInit, inject } from '@angular/core';
import { CommonModule } from '@angular/common';
import { ActivatedRoute, RouterLink } from '@angular/router';
import { ClientService } from '../../../core/services/client.service';
import { VehicleService } from '../../../core/services/vehicle.service';
import { AuthService } from '../../../core/services/auth.service';
import { Client } from '../../../core/models/client.model';
import { Vehicle } from '../../../core/models/vehicle.model';

@Component({
  selector: 'app-client-detail',
  standalone: true,
  imports: [CommonModule, RouterLink],
  templateUrl: './client-detail.component.html',
  styleUrl: './client-detail.component.scss'
})
export class ClientDetailComponent implements OnInit {
  private route = inject(ActivatedRoute);
  private clientService = inject(ClientService);
  private vehicleService = inject(VehicleService);
  private authService = inject(AuthService);

  client: Client | null = null;
  vehicles: Vehicle[] = [];
  loading = true;

  ngOnInit(): void {
    const id = this.route.snapshot.paramMap.get('id');
    const garageId = this.authService.getGarageId();
    if (!id || !garageId) return;

    this.clientService.getClient(garageId, id).subscribe({
      next: (client) => {
        this.client = client;
        this.loading = false;
        this.loadVehicles(garageId, id);
      },
      error: () => {
        this.loading = false;
      }
    });
  }

  private loadVehicles(garageId: string, clientId: string): void {
    this.vehicleService.getByClient(garageId, clientId).subscribe({
      next: (vehicles) => {
        this.vehicles = vehicles;
      }
    });
  }
}
