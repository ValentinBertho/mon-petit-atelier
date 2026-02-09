import { Component, OnInit, inject } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { VehicleService } from '../../../core/services/vehicle.service';
import { AuthService } from '../../../core/services/auth.service';
import { Vehicle } from '../../../core/models/vehicle.model';

@Component({
  selector: 'app-vehicle-list',
  standalone: true,
  imports: [CommonModule, FormsModule, RouterLink],
  templateUrl: './vehicle-list.component.html',
  styleUrl: './vehicle-list.component.scss'
})
export class VehicleListComponent implements OnInit {
  private vehicleService = inject(VehicleService);
  private authService = inject(AuthService);

  vehicles: Vehicle[] = [];
  loading = true;
  page = 0;
  size = 20;
  totalPages = 0;
  totalElements = 0;

  ngOnInit(): void {
    this.loadVehicles();
  }

  loadVehicles(): void {
    const garageId = this.authService.getGarageId();
    if (!garageId) return;

    this.loading = true;
    this.vehicleService.getVehicles(garageId, this.page, this.size).subscribe({
      next: (data) => {
        this.vehicles = data.content || [];
        this.totalPages = data.totalPages || 0;
        this.totalElements = data.totalElements || 0;
        this.loading = false;
      },
      error: () => {
        this.loading = false;
      }
    });
  }

  goToPage(p: number): void {
    this.page = p;
    this.loadVehicles();
  }

  deleteVehicle(id: string): void {
    if (!confirm('Supprimer ce vehicule ?')) return;
    const garageId = this.authService.getGarageId();
    if (!garageId) return;

    this.vehicleService.deleteVehicle(garageId, id).subscribe({
      next: () => this.loadVehicles()
    });
  }
}
