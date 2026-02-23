import { Component, OnInit, inject } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { AppointmentService } from '../../../core/services/appointment.service';
import { AuthService } from '../../../core/services/auth.service';
import { Appointment } from '../../../core/models/appointment.model';

@Component({
  selector: 'app-my-schedule',
  standalone: true,
  imports: [CommonModule, FormsModule, RouterLink],
  templateUrl: './my-schedule.component.html',
  styleUrl: './my-schedule.component.scss'
})
export class MyScheduleComponent implements OnInit {
  private appointmentService = inject(AppointmentService);
  private authService = inject(AuthService);

  selectedDate = new Date().toISOString().split('T')[0];
  appointments: Appointment[] = [];
  loading = true;

  ngOnInit(): void {
    this.loadAppointments();
  }

  loadAppointments(): void {
    const garageId = this.authService.getGarageId();
    const user = this.authService.getCurrentUser();
    if (!garageId || !user) {
      this.loading = false;
      return;
    }

    const fullName = `${user.firstName} ${user.lastName}`.trim().toLowerCase();

    this.loading = true;
    this.appointmentService.getAppointments(garageId, this.selectedDate).subscribe({
      next: (appointments) => {
        this.appointments = (appointments || [])
          .filter(apt => (apt.mechanicFullName || '').trim().toLowerCase() === fullName)
          .sort((a, b) => a.startTime.localeCompare(b.startTime));
        this.loading = false;
      },
      error: () => this.loading = false
    });
  }
}
