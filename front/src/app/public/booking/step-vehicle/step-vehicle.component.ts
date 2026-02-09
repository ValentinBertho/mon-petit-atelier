import { Component, OnInit } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { ActivatedRoute, Router } from '@angular/router';
import { BookingStateService } from '../booking-state.service';

@Component({
  selector: 'app-step-vehicle',
  standalone: true,
  imports: [CommonModule, FormsModule],
  templateUrl: './step-vehicle.component.html',
  styleUrl: './step-vehicle.component.scss'
})
export class StepVehicleComponent implements OnInit {
  currentStep = 3;
  slug = '';

  registrationNumber = '';
  vehicleBrand = '';
  vehicleModel = '';

  constructor(
    private route: ActivatedRoute,
    private router: Router,
    public bookingState: BookingStateService
  ) {}

  ngOnInit(): void {
    this.slug = this.route.parent?.snapshot.paramMap.get('slug')
      || this.route.snapshot.paramMap.get('slug')
      || '';

    // Redirect if previous steps not completed
    if (!this.bookingState.state.selectedSlot) {
      this.router.navigate(['/garage', this.slug, 'book']);
      return;
    }

    // Restore values if already filled
    const state = this.bookingState.state;
    this.registrationNumber = state.registrationNumber;
    this.vehicleBrand = state.vehicleBrand;
    this.vehicleModel = state.vehicleModel;
  }

  get isValid(): boolean {
    return this.registrationNumber.trim().length > 0;
  }

  goNext(): void {
    if (this.isValid) {
      this.bookingState.update({
        registrationNumber: this.registrationNumber.trim(),
        vehicleBrand: this.vehicleBrand.trim(),
        vehicleModel: this.vehicleModel.trim()
      });
      this.router.navigate(['/garage', this.slug, 'book', 'client']);
    }
  }

  goBack(): void {
    this.router.navigate(['/garage', this.slug, 'book', 'slot']);
  }
}
