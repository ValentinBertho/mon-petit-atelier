import { Component, EventEmitter, Input, OnChanges, OnInit, Output, SimpleChanges, inject } from '@angular/core';
import { CommonModule } from '@angular/common';
import { ReactiveFormsModule, FormBuilder, FormGroup, Validators, FormsModule } from '@angular/forms';
import { VehicleService } from '../../../core/services/vehicle.service';
import { Vehicle } from '../../../core/models/vehicle.model';
import { CarSideComponent } from '../../illustrations/car-side.component';

export interface VehicleSelection {
  mode: 'existing';
  vehicleId: string;
  vehicle: Vehicle;
}

export interface NewVehicleSelection {
  mode: 'new';
  formValue: {
    registrationNumber: string;
    brand: string;
    model: string;
    year: number | null;
    fuelType: string;
  };
}

export type VehicleSelectionEvent = VehicleSelection | NewVehicleSelection | null;

@Component({
  selector: 'app-vehicle-selector',
  standalone: true,
  imports: [CommonModule, ReactiveFormsModule, FormsModule, CarSideComponent],
  templateUrl: './vehicle-selector.component.html',
  styleUrl: './vehicle-selector.component.scss'
})
export class VehicleSelectorComponent implements OnInit, OnChanges {
  @Input() garageId!: string;
  @Input() clientId: string | null = null;
  @Input() selectedVehicleId: string | null = null;
  /** When true, a vehicle is always required (no "Aucun" option) */
  @Input() required = false;
  @Input() isEditMode = false;

  @Output() vehicleSelected = new EventEmitter<VehicleSelectionEvent>();
  @Output() newVehicleFormChange = new EventEmitter<FormGroup>();

  private vehicleService = inject(VehicleService);
  private fb = inject(FormBuilder);

  vehicles: Vehicle[] = [];
  mode: 'none' | 'existing' | 'new' = 'none';

  newVehicleForm!: FormGroup;

  fuelTypes = ['ESSENCE', 'DIESEL', 'HYBRIDE', 'ELECTRIQUE', 'GPL', 'AUTRE'];

  get selectedVehicle(): Vehicle | undefined {
    return this.vehicles.find(v => v.id === this.selectedVehicleId);
  }

  ngOnInit(): void {
    this.newVehicleForm = this.fb.group({
      registrationNumber: ['', Validators.required],
      brand: [''],
      model: [''],
      year: [null],
      fuelType: ['']
    });
    this.newVehicleFormChange.emit(this.newVehicleForm);
  }

  ngOnChanges(changes: SimpleChanges): void {
    if (changes['clientId']) {
      const clientId = changes['clientId'].currentValue as string | null;
      if (clientId && this.garageId) {
        this.loadVehicles(clientId);
      } else {
        this.vehicles = [];
        this.mode = 'none';
        this.vehicleSelected.emit(null);
      }
    }
  }

  private loadVehicles(clientId: string): void {
    this.vehicleService.getByClient(this.garageId, clientId).subscribe({
      next: (vehicles) => {
        this.vehicles = vehicles;
        this.mode = vehicles.length > 0 ? 'existing' : 'none';
        this.vehicleSelected.emit(null);
      }
    });
  }

  setMode(m: 'none' | 'existing' | 'new'): void {
    this.mode = m;
    if (m !== 'new') {
      this.vehicleSelected.emit(null);
    }
    if (m === 'new') {
      this.newVehicleForm.reset();
    }
  }

  selectVehicle(v: Vehicle): void {
    this.mode = 'existing';
    this.vehicleSelected.emit({ mode: 'existing', vehicleId: v.id, vehicle: v });
  }

  isSelected(v: Vehicle): boolean {
    return this.selectedVehicleId === v.id;
  }

  getVehicleLabel(v: Vehicle): string {
    return [v.brand, v.model].filter(Boolean).join(' ') || v.registrationNumber || '—';
  }

  /** Called by parent before submit to validate and get new vehicle form value */
  getNewVehicleFormGroup(): FormGroup {
    return this.newVehicleForm;
  }

  trackById = (i: number, item: any) => item?.id ?? i;
  trackByValue = (i: number, v: any) => v;
}
