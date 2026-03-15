import { Component, OnInit, inject } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { VehicleService } from '../../../core/services/vehicle.service';
import { AuthService } from '../../../core/services/auth.service';
import { Vehicle } from '../../../core/models/vehicle.model';
import { CardComponent, SpinnerComponent } from '../../../shared/components';
import { ToastService } from '../../../shared/components/toast/toast.service';

@Component({
  selector: 'app-vehicle-list',
  standalone: true,
  imports: [CommonModule, FormsModule, RouterLink, CardComponent, SpinnerComponent],
  templateUrl: './vehicle-list.component.html',
  styleUrl: './vehicle-list.component.scss'
})
export class VehicleListComponent implements OnInit {
  private vehicleService = inject(VehicleService);
  private authService = inject(AuthService);
  private toastService = inject(ToastService);

  allVehicles: Vehicle[] = [];
  filteredVehicles: Vehicle[] = [];
  archivedVehicles: Vehicle[] = [];
  showArchived = false;
  loading = true;
  loadingArchived = false;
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

  getVehicleIcon(vehicleType?: string): string {
    const icons: Record<string, string> = {
      'AUTO': '🚗',
      'MOTO': '🏍️',
      'TRUCK': '🚚',
      'VAN': '🚐'
    };
    return icons[vehicleType || 'AUTO'] || '🚗';
  }

  archiveVehicle(vehicle: Vehicle): void {
    const label = `${vehicle.registrationNumber} (${vehicle.brand || ''} ${vehicle.model || ''})`.trim();
    if (!confirm(`Archiver le véhicule "${label}" ? Il sera masqué de votre liste et pourra être restauré.`)) return;

    const garageId = this.authService.getGarageId();
    if (!garageId) return;

    this.vehicleService.archiveVehicle(garageId, vehicle.id).subscribe({
      next: () => {
        this.toastService.success('Véhicule archivé');
        this.loadVehicles();
      },
      error: () => {
        this.toastService.error('Impossible d\'archiver ce véhicule.');
      }
    });
  }

  toggleArchived(): void {
    this.showArchived = !this.showArchived;
    if (this.showArchived) {
      this.loadArchivedVehicles();
    }
  }

  loadArchivedVehicles(): void {
    const garageId = this.authService.getGarageId();
    if (!garageId) return;
    this.loadingArchived = true;
    this.vehicleService.getArchivedVehicles(garageId).subscribe({
      next: (data) => {
        this.archivedVehicles = data || [];
        this.loadingArchived = false;
      },
      error: () => { this.loadingArchived = false; }
    });
  }

  restoreVehicle(vehicle: Vehicle): void {
    const garageId = this.authService.getGarageId();
    if (!garageId) return;
    this.vehicleService.restoreVehicle(garageId, vehicle.id).subscribe({
      next: () => {
        this.toastService.success('Véhicule restauré');
        this.loadArchivedVehicles();
        this.loadVehicles();
      },
      error: () => {
        this.toastService.error('Impossible de restaurer ce véhicule.');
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
