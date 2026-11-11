import { Component, OnInit, inject, HostListener } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { ClientPortalService } from '../../../core/services/client-portal.service';
import { VehicleLabelService, VehicleType } from '../../../core/services/vehicle-label.service';
import { ConfirmDialogService } from '../../../shared/services/confirm-dialog.service';

@Component({
  selector: 'app-portal-vehicles',
  standalone: true,
  imports: [CommonModule, FormsModule, RouterLink],
  templateUrl: './portal-vehicles.component.html',
  styleUrl: './portal-vehicles.component.scss'
})
export class PortalVehiclesComponent implements OnInit {
  private portalService = inject(ClientPortalService);
  labelService = inject(VehicleLabelService);
  private confirmService = inject(ConfirmDialogService);
  vehicles: any[] = [];
  loading = true;
  showModal = false;
  editingVehicle: any = null;
  saving = false;
  maxYear = new Date().getFullYear() + 1;

  form: any = {
    vehicleType: 'AUTO',
    registrationNumber: '',
    serialNumber: '',
    brand: '',
    model: '',
    year: null,
    fuelType: '',
    mileage: null,
    notes: ''
  };

  @HostListener('document:keydown.escape')
  onEscape(): void {
    if (this.showModal) this.closeModal();
  }

  ngOnInit(): void {
    this.loadVehicles();
  }

  loadVehicles(): void {
    this.loading = true;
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

  openCreateModal(): void {
    this.editingVehicle = null;
    this.resetForm();
    this.showModal = true;
  }

  openEditModal(vehicle: any): void {
    this.editingVehicle = vehicle;
    this.form = {
      vehicleType: vehicle.vehicleType || 'AUTO',
      registrationNumber: vehicle.registrationNumber || '',
      serialNumber: vehicle.serialNumber || '',
      brand: vehicle.brand || '',
      model: vehicle.model || '',
      year: vehicle.year || null,
      fuelType: vehicle.fuelType || '',
      mileage: vehicle.mileage || null,
      notes: vehicle.notes || ''
    };
    this.showModal = true;
  }

  closeModal(): void {
    this.showModal = false;
    this.editingVehicle = null;
    this.resetForm();
  }

  resetForm(): void {
    this.form = {
      vehicleType: 'AUTO',
      registrationNumber: '',
      serialNumber: '',
      brand: '',
      model: '',
      year: null,
      fuelType: '',
      mileage: null,
      notes: ''
    };
  }

  saveVehicle(): void {
    if (this.saving) return;

    const request = { ...this.form };

    // Validation simple
    if (this.form.vehicleType === 'CYCLE') {
      if (!this.form.serialNumber && !this.form.brand) {
        alert('Veuillez renseigner au moins le numéro de série ou la marque');
        return;
      }
    } else {
      if (!this.form.registrationNumber && !this.form.brand) {
        alert('Veuillez renseigner au moins l\'immatriculation ou la marque');
        return;
      }
    }

    this.saving = true;

    if (this.editingVehicle) {
      // Mise à jour
      this.portalService.updateVehicle(this.editingVehicle.id, request).subscribe({
        next: () => {
          this.saving = false;
          this.closeModal();
          this.loadVehicles();
        },
        error: (err) => {
          this.saving = false;
          alert('Erreur lors de la mise à jour du véhicule');
          console.error(err);
        }
      });
    } else {
      // Création
      this.portalService.createVehicle(request).subscribe({
        next: () => {
          this.saving = false;
          this.closeModal();
          this.loadVehicles();
        },
        error: (err) => {
          this.saving = false;
          alert('Erreur lors de la création du véhicule');
          console.error(err);
        }
      });
    }
  }

  async deleteVehicle(vehicle: any): Promise<void> {
    if (!await this.confirmService.confirm(`Archiver ce véhicule (${vehicle.brand} ${vehicle.model}) ? Il ne sera plus visible mais vos données seront conservées.`)) {
      return;
    }

    this.portalService.archiveVehicle(vehicle.id).subscribe({
      next: () => {
        this.loadVehicles();
      },
      error: (err) => {
        alert('Erreur lors de l\'archivage du véhicule');
        console.error(err);
      }
    });
  }
}
