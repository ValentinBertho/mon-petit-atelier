import { Component, OnInit, inject } from '@angular/core';
import { CommonModule } from '@angular/common';
import { ReactiveFormsModule, FormBuilder, FormGroup, FormArray, Validators } from '@angular/forms';
import { Router, RouterLink } from '@angular/router';
import { RepairOrderService } from '../../../core/services/repair-order.service';
import { ClientService } from '../../../core/services/client.service';
import { VehicleService } from '../../../core/services/vehicle.service';
import { AuthService } from '../../../core/services/auth.service';
import { Client } from '../../../core/models/client.model';
import { Vehicle } from '../../../core/models/vehicle.model';

@Component({
  selector: 'app-repair-order-form',
  standalone: true,
  imports: [CommonModule, ReactiveFormsModule, RouterLink],
  templateUrl: './repair-order-form.component.html',
  styleUrl: './repair-order-form.component.scss'
})
export class RepairOrderFormComponent implements OnInit {
  private fb = inject(FormBuilder);
  private repairOrderService = inject(RepairOrderService);
  private clientService = inject(ClientService);
  private vehicleService = inject(VehicleService);
  private authService = inject(AuthService);
  private router = inject(Router);

  form!: FormGroup;
  clients: Client[] = [];
  vehicles: Vehicle[] = [];
  saving = false;
  error = '';
  lineTypes = ['PART', 'LABOR', 'OTHER'];

  ngOnInit(): void {
    this.form = this.fb.group({
      clientId: ['', Validators.required],
      vehicleId: ['', Validators.required],
      description: [''],
      notes: [''],
      laborHours: [0],
      hourlyRate: [45],
      mechanicId: [''],
      lines: this.fb.array([])
    });

    const garageId = this.authService.getGarageId();
    if (!garageId) return;

    this.clientService.getClients(garageId, 0, 1000).subscribe({
      next: (data) => this.clients = data.content || []
    });
  }

  get lines(): FormArray {
    return this.form.get('lines') as FormArray;
  }

  onClientChange(): void {
    const clientId = this.form.get('clientId')?.value;
    const garageId = this.authService.getGarageId();
    if (!garageId || !clientId) {
      this.vehicles = [];
      return;
    }

    this.vehicleService.getByClient(garageId, clientId).subscribe({
      next: (vehicles) => this.vehicles = vehicles
    });
  }

  addLine(): void {
    this.lines.push(this.fb.group({
      description: ['', Validators.required],
      quantity: [1, [Validators.required, Validators.min(1)]],
      unitPrice: [0, [Validators.required, Validators.min(0)]],
      lineType: ['PART', Validators.required]
    }));
  }

  removeLine(index: number): void {
    this.lines.removeAt(index);
  }

  getLineTotal(index: number): number {
    const line = this.lines.at(index);
    return (line.get('quantity')?.value || 0) * (line.get('unitPrice')?.value || 0);
  }

  getTotalLines(): number {
    let total = 0;
    for (let i = 0; i < this.lines.length; i++) {
      total += this.getLineTotal(i);
    }
    return total;
  }

  getTotalLabor(): number {
    return (this.form.get('laborHours')?.value || 0) * (this.form.get('hourlyRate')?.value || 0);
  }

  getGrandTotal(): number {
    return this.getTotalLines() + this.getTotalLabor();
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

    this.repairOrderService.createRepairOrder(garageId, this.form.value).subscribe({
      next: (ro) => {
        this.router.navigate(['/repair-orders', ro.id]);
      },
      error: (err) => {
        this.saving = false;
        this.error = err.error?.message || 'Une erreur est survenue.';
      }
    });
  }
}
