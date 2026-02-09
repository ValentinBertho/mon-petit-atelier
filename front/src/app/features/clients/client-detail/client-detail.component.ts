import { Component, OnInit, inject } from '@angular/core';
import { CommonModule } from '@angular/common';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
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
  private router = inject(Router);
  private clientService = inject(ClientService);
  private vehicleService = inject(VehicleService);
  private authService = inject(AuthService);

  client: Client | null = null;
  vehicles: Vehicle[] = [];
  loading = true;
  loadingVehicles = false;
  error = '';

  private garageId = '';
  private clientId = '';

  ngOnInit(): void {
    this.clientId = this.route.snapshot.paramMap.get('id') || '';
    this.garageId = this.authService.getGarageId() || '';

    if (!this.clientId || !this.garageId) {
      this.error = 'Client introuvable.';
      this.loading = false;
      return;
    }

    this.loadClient();
  }

  private loadClient(): void {
    this.loading = true;
    this.error = '';

    this.clientService.getClient(this.garageId, this.clientId).subscribe({
      next: (client) => {
        this.client = client;
        this.loading = false;
        this.loadVehicles();
      },
      error: () => {
        this.error = 'Impossible de charger les informations du client.';
        this.loading = false;
      }
    });
  }

  private loadVehicles(): void {
    this.loadingVehicles = true;
    this.vehicleService.getByClient(this.garageId, this.clientId).subscribe({
      next: (vehicles) => {
        this.vehicles = vehicles;
        this.loadingVehicles = false;
      },
      error: () => {
        this.loadingVehicles = false;
      }
    });
  }

  deleteClient(): void {
    if (!this.client) return;
    const fullName = `${this.client.firstName} ${this.client.lastName}`;
    if (!confirm(`Supprimer le client "${fullName}" ? Cette action est irreversible.`)) return;

    this.clientService.deleteClient(this.garageId, this.clientId).subscribe({
      next: () => {
        this.router.navigate(['/clients']);
      },
      error: () => {
        this.error = 'Impossible de supprimer ce client.';
      }
    });
  }

  formatDate(dateStr: string): string {
    if (!dateStr) return '-';
    return new Date(dateStr).toLocaleDateString('fr-FR', {
      day: '2-digit',
      month: 'long',
      year: 'numeric'
    });
  }

  formatShortDate(dateStr: string): string {
    if (!dateStr) return '-';
    return new Date(dateStr).toLocaleDateString('fr-FR', {
      day: '2-digit',
      month: '2-digit',
      year: 'numeric'
    });
  }

  isMotOverdue(dateStr: string): boolean {
    if (!dateStr) return false;
    return new Date(dateStr) < new Date();
  }
}
