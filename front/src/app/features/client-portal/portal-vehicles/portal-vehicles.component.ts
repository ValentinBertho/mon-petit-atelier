import { PlateComponent } from '../../../shared/components/plate/plate.component';
import { Component, OnInit, inject, HostListener } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { ClientPortalService } from '../../../core/services/client-portal.service';
import { VehicleLabelService, VehicleType } from '../../../core/services/vehicle-label.service';
import { ConfirmDialogService } from '../../../shared/services/confirm-dialog.service';
import { ToastService } from '../../../shared/components/toast/toast.service';
import { BIKE_TYPES, bikeTypeLabel } from '../../../core/models/bike-types';

@Component({
  selector: 'app-portal-vehicles',
  standalone: true,
  imports: [PlateComponent, CommonModule, FormsModule, RouterLink],
  templateUrl: './portal-vehicles.component.html',
  styleUrl: './portal-vehicles.component.scss'
})
export class PortalVehiclesComponent implements OnInit {
  private portalService = inject(ClientPortalService);
  labelService = inject(VehicleLabelService);
  private confirmService = inject(ConfirmDialogService);
  private toastService = inject(ToastService);
  readonly bikeTypes = BIKE_TYPES;
  readonly bikeTypeLabel = bikeTypeLabel;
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
    bikeType: '',
    brand: '',
    model: '',
    year: null,
    fuelType: '',
    mileage: null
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
      bikeType: vehicle.bikeType || '',
      brand: vehicle.brand || '',
      model: vehicle.model || '',
      year: vehicle.year || null,
      fuelType: vehicle.fuelType || '',
      mileage: vehicle.mileage || null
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
      bikeType: '',
      brand: '',
      model: '',
      year: null,
      fuelType: '',
      mileage: null
    };
  }

  saveVehicle(): void {
    if (this.saving) return;

    const request = { ...this.form, bikeType: this.form.vehicleType === 'CYCLE' ? (this.form.bikeType || null) : null };

    // Validation simple
    if (this.form.vehicleType === 'CYCLE') {
      if (!this.form.serialNumber && !this.form.brand) {
        this.toastService.error('Indiquez au moins le numéro de série ou la marque du vélo.');
        return;
      }
    } else {
      if (!this.form.registrationNumber && !this.form.brand) {
        this.toastService.error('Indiquez au moins l\'immatriculation ou la marque.');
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
          this.toastService.success('Modifications enregistrées');
        },
        error: () => {
          this.saving = false;
          this.toastService.error('Impossible d\'enregistrer les modifications.');
        }
      });
    } else {
      // Création
      this.portalService.createVehicle(request).subscribe({
        next: () => {
          this.saving = false;
          this.closeModal();
          this.loadVehicles();
          this.toastService.success(this.form.vehicleType === 'CYCLE' ? 'Vélo ajouté' : 'Véhicule ajouté');
        },
        error: () => {
          this.saving = false;
          this.toastService.error('Impossible d\'ajouter ce véhicule.');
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
        this.toastService.success('Archivé');
      },
      error: () => {
        this.toastService.error('Impossible d\'archiver ce véhicule.');
      }
    });
  }
}
