import { Component, OnInit, inject } from '@angular/core';
import { CommonModule } from '@angular/common';
import { ReactiveFormsModule, FormBuilder, FormGroup, FormArray, Validators } from '@angular/forms';
import { Router, RouterLink, ActivatedRoute } from '@angular/router';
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
  private route = inject(ActivatedRoute);

  form!: FormGroup;
  clients: Client[] = [];
  vehicles: Vehicle[] = [];
  saving = false;
  error = '';
  lineTypes = ['PART', 'LABOR', 'OTHER'];
  repairOrderId: string | null = null;
  isEditMode = false;

  ngOnInit(): void {
    // Check if we're in edit mode
    this.repairOrderId = this.route.snapshot.paramMap.get('id');
    this.isEditMode = !!this.repairOrderId;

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
      next: (data) => {
        this.clients = data.content || [];

        // Load repair order data if editing
        if (this.isEditMode && this.repairOrderId) {
          this.loadRepairOrderData(garageId, this.repairOrderId);
        }
      }
    });
  }

  private loadRepairOrderData(garageId: string, repairOrderId: string): void {
    this.repairOrderService.getRepairOrder(garageId, repairOrderId).subscribe({
      next: (ro) => {
        // Extract labor line if exists (new format)
        let laborHours = ro.laborHours || 0;
        let hourlyRate = ro.hourlyRate || 45;
        const nonLaborLines = [];

        if (ro.lines && ro.lines.length > 0) {
          for (const line of ro.lines) {
            if (line.lineType === 'LABOR') {
              // Extract labor info from LABOR line
              laborHours = line.quantity || 0;
              hourlyRate = line.unitPrice || 45;
            } else {
              // Keep non-LABOR lines
              nonLaborLines.push(line);
            }
          }
        }

        // Patch form with repair order data
        this.form.patchValue({
          clientId: ro.clientId,
          vehicleId: ro.vehicleId || '',
          description: ro.description || '',
          notes: ro.notes || '',
          laborHours: laborHours,
          hourlyRate: hourlyRate,
          mechanicId: ro.mechanicId || ''
        });

        // Load vehicles for the client
        if (ro.clientId) {
          this.vehicleService.getByClient(garageId, ro.clientId).subscribe({
            next: (vehicles) => this.vehicles = vehicles
          });
        }

        // Load existing non-LABOR lines
        nonLaborLines.forEach(line => {
          this.lines.push(this.fb.group({
            description: [line.description || '', Validators.required],
            quantity: [line.quantity || 1, [Validators.required, Validators.min(1)]],
            unitPrice: [line.unitPrice || 0, [Validators.required, Validators.min(0)]],
            tvaRate: [line.tvaRate ?? 20, Validators.required],
            lineType: [line.lineType || 'PART', Validators.required]
          }));
        });
      },
      error: (err) => {
        this.error = 'Erreur lors du chargement de l\'ordre de réparation';
      }
    });
  }

  get lines(): FormArray {
    return this.form.get('lines') as FormArray;
  }

  getSelectedClientName(): string {
    const clientId = this.form.get('clientId')?.value;
    const c = this.clients.find(x => x.id === clientId);
    return c ? `${c.firstName} ${c.lastName}` : '-';
  }

  getSelectedVehicleName(): string {
    const vehicleId = this.form.get('vehicleId')?.value;
    const v = this.vehicles.find(x => x.id === vehicleId);
    return v ? `${v.registrationNumber} - ${v.brand} ${v.model}` : '-';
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
      tvaRate: [20, Validators.required],
      lineType: ['PART', Validators.required]
    }));
  }

  removeLine(index: number): void {
    this.lines.removeAt(index);
  }

  getLineHt(index: number): number {
    const line = this.lines.at(index);
    return (line.get('quantity')?.value || 0) * (line.get('unitPrice')?.value || 0);
  }

  getLineTtc(index: number): number {
    const ht = this.getLineHt(index);
    const tvaRate = this.lines.at(index).get('tvaRate')?.value || 0;
    return ht * (1 + tvaRate / 100);
  }

  getTotalLinesHt(): number {
    let total = 0;
    for (let i = 0; i < this.lines.length; i++) {
      total += this.getLineHt(i);
    }
    return total;
  }

  getTotalLinesTva(): number {
    return this.getTotalLinesTtc() - this.getTotalLinesHt();
  }

  getTotalLinesTtc(): number {
    let total = 0;
    for (let i = 0; i < this.lines.length; i++) {
      total += this.getLineTtc(i);
    }
    return total;
  }

  getTotalLabor(): number {
    return (this.form.get('laborHours')?.value || 0) * (this.form.get('hourlyRate')?.value || 0);
  }

  getGrandTotal(): number {
    return this.getTotalLinesTtc() + this.getTotalLabor();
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

    // Prepare the data with labor converted to a line
    const formValue = { ...this.form.value };
    const laborHours = formValue.laborHours || 0;
    const hourlyRate = formValue.hourlyRate || 0;

    // If there's labor, add it as a LABOR line
    if (laborHours > 0 && hourlyRate > 0) {
      const laborLine = {
        description: 'Main d\'œuvre',
        quantity: laborHours,
        unitPrice: hourlyRate,
        tvaRate: 20,
        lineType: 'LABOR'
      };
      formValue.lines = [...(formValue.lines || []), laborLine];
    }

    // Remove laborHours and hourlyRate from the request as they're now in lines
    delete formValue.laborHours;
    delete formValue.hourlyRate;

    if (this.isEditMode && this.repairOrderId) {
      // Update existing repair order
      this.repairOrderService.updateRepairOrder(garageId, this.repairOrderId, formValue).subscribe({
        next: (ro) => {
          this.router.navigate(['/repair-orders', ro.id]);
        },
        error: (err) => {
          this.saving = false;
          this.error = err.error?.message || 'Une erreur est survenue.';
        }
      });
    } else {
      // Create new repair order
      this.repairOrderService.createRepairOrder(garageId, formValue).subscribe({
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
}
