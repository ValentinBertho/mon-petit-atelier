import { Component, OnInit, inject } from '@angular/core';
import { CommonModule } from '@angular/common';
import { ReactiveFormsModule, FormBuilder, FormGroup, Validators } from '@angular/forms';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { VehicleService } from '../../../core/services/vehicle.service';
import { ClientService } from '../../../core/services/client.service';
import { AuthService } from '../../../core/services/auth.service';
import { Client } from '../../../core/models/client.model';

@Component({
  selector: 'app-vehicle-form',
  standalone: true,
  imports: [CommonModule, ReactiveFormsModule, RouterLink],
  templateUrl: './vehicle-form.component.html',
  styleUrl: './vehicle-form.component.scss'
})
export class VehicleFormComponent implements OnInit {
  private fb = inject(FormBuilder);
  private vehicleService = inject(VehicleService);
  private clientService = inject(ClientService);
  private authService = inject(AuthService);
  private route = inject(ActivatedRoute);
  private router = inject(Router);

  form!: FormGroup;
  isEdit = false;
  vehicleId = '';
  clients: Client[] = [];
  loading = false;
  saving = false;
  error = '';

  fuelTypes = ['ESSENCE', 'DIESEL', 'ELECTRIQUE', 'HYBRIDE', 'GPL', 'AUTRE'];

  ngOnInit(): void {
    this.form = this.fb.group({
      registrationNumber: ['', Validators.required],
      brand: [''],
      model: [''],
      year: [null],
      vin: [''],
      fuelType: [''],
      mileage: [null],
      nextMotDate: [''],
      nextServiceDate: [''],
      notes: [''],
      clientId: ['', Validators.required]
    });

    this.loadClients();

    this.vehicleId = this.route.snapshot.paramMap.get('id') || '';
    if (this.vehicleId) {
      this.isEdit = true;
      this.loadVehicle();
    }
  }

  private loadClients(): void {
    const garageId = this.authService.getGarageId();
    if (!garageId) return;

    this.clientService.getClients(garageId, 0, 1000).subscribe({
      next: (data) => {
        this.clients = data.content || [];
      }
    });
  }

  private loadVehicle(): void {
    const garageId = this.authService.getGarageId();
    if (!garageId) return;

    this.loading = true;
    this.vehicleService.getVehicle(garageId, this.vehicleId).subscribe({
      next: (vehicle) => {
        this.form.patchValue(vehicle);
        this.loading = false;
      },
      error: () => {
        this.error = 'Impossible de charger le vehicule.';
        this.loading = false;
      }
    });
  }

  onSubmit(): void {
    if (this.form.invalid) {
      this.form.markAllAsTouched();
      return;
    }

    const garageId = this.authService.getGarageId();
    if (!garageId) return;

    this.saving = true;
    this.error = '';
    const data = this.form.value;

    const obs = this.isEdit
      ? this.vehicleService.updateVehicle(garageId, this.vehicleId, data)
      : this.vehicleService.createVehicle(garageId, data);

    obs.subscribe({
      next: () => {
        this.router.navigate(['/vehicles']);
      },
      error: (err) => {
        this.saving = false;
        this.error = err.error?.message || 'Une erreur est survenue.';
      }
    });
  }
}
