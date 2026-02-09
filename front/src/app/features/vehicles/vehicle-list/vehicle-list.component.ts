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

  allVehicles: Vehicle[] = [];
  filteredVehicles: Vehicle[] = [];
  loading = true;
  error = '';
  searchQuery = '';

  ngOnInit(): void {
    this.loadVehicles();
  }

  loadVehicles(): void {
    const garageId = this.authService.getGarageId();
    if (!garageId) {
      this.error = 'Aucun garage associe.';
      this.loading = false;
      return;
    }

    this.loading = true;
    this.error = '';
    this.vehicleService.getVehicles(garageId).subscribe({
      next: (data) => {
        this.allVehicles = data || [];
        this.applyFilter();
        this.loading = false;
      },
      error: () => {
        this.error = 'Impossible de charger la liste des vehicules.';
        this.loading = false;
      }
    });
  }

  onSearchInput(): void {
    this.applyFilter();
  }

  clearSearch(): void {
    this.searchQuery = '';
    this.applyFilter();
  }

  private applyFilter(): void {
    if (!this.searchQuery.trim()) {
      this.filteredVehicles = [...this.allVehicles];
      return;
    }

    const query = this.searchQuery.toLowerCase().trim();
    this.filteredVehicles = this.allVehicles.filter(v =>
      (v.registrationNumber && v.registrationNumber.toLowerCase().includes(query)) ||
      (v.brand && v.brand.toLowerCase().includes(query)) ||
      (v.model && v.model.toLowerCase().includes(query)) ||
      (v.clientFullName && v.clientFullName.toLowerCase().includes(query)) ||
      (v.vin && v.vin.toLowerCase().includes(query))
    );
  }

  deleteVehicle(vehicle: Vehicle): void {
    const label = `${vehicle.registrationNumber} (${vehicle.brand || ''} ${vehicle.model || ''})`.trim();
    if (!confirm(`Supprimer le vehicule "${label}" ? Cette action est irreversible.`)) return;

    const garageId = this.authService.getGarageId();
    if (!garageId) return;

    this.vehicleService.deleteVehicle(garageId, vehicle.id).subscribe({
      next: () => this.loadVehicles(),
      error: () => {
        this.error = 'Impossible de supprimer ce vehicule. Il a peut-etre des rendez-vous associes.';
      }
    });
  }

  formatDate(dateStr: string): string {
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

  formatMileage(mileage: number | null): string {
    if (!mileage) return '-';
    return mileage.toLocaleString('fr-FR') + ' km';
  }
}
