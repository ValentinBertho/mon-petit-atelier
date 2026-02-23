import { Component, OnInit, computed, inject, signal } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { AppointmentService } from '../../../core/services/appointment.service';
import { MechanicService } from '../../../core/services/mechanic.service';
import { AuthService } from '../../../core/services/auth.service';
import { Appointment } from '../../../core/models/appointment.model';

interface MechanicBucket {
  mechanicName: string;
  appointments: Appointment[];
}

@Component({
  selector: 'app-mechanic-planning',
  standalone: true,
  imports: [CommonModule, FormsModule],
  templateUrl: './mechanic-planning.component.html',
  styleUrl: './mechanic-planning.component.scss'
})
export class MechanicPlanningComponent implements OnInit {
  private appointmentService = inject(AppointmentService);
  private mechanicService = inject(MechanicService);
  private authService = inject(AuthService);

  loading = signal(false);
  selectedDate = this.getToday();
  appointments = signal<Appointment[]>([]);
  mechanics = signal<any[]>([]);

  groupedAppointments = computed<MechanicBucket[]>(() => {
    const allAppointments = this.appointments();
    const mechanics = this.mechanics();

    const map = new Map<string, Appointment[]>();

    mechanics.forEach(mechanic => {
      const name = `${mechanic.firstName ?? ''} ${mechanic.lastName ?? ''}`.trim();
      if (name) {
        map.set(name, []);
      }
    });

    allAppointments.forEach(appointment => {
      const mechanicName = appointment.mechanicFullName || 'Non assigné';
      const list = map.get(mechanicName) ?? [];
      list.push(appointment);
      map.set(mechanicName, list);
    });

    return Array.from(map.entries())
      .map(([mechanicName, appointments]) => ({
        mechanicName,
        appointments: appointments.sort((a, b) => a.startTime.localeCompare(b.startTime))
      }))
      .sort((a, b) => {
        if (a.mechanicName === 'Non assigné') return 1;
        if (b.mechanicName === 'Non assigné') return -1;
        return a.mechanicName.localeCompare(b.mechanicName);
      });
  });

  ngOnInit(): void {
    this.loadData();
  }

  loadData(): void {
    const garageId = this.authService.getGarageId();
    if (!garageId) {
      return;
    }

    this.loading.set(true);

    this.mechanicService.getMechanics(garageId).subscribe({
      next: (mechanics) => {
        this.mechanics.set(mechanics || []);
      }
    });

    this.appointmentService.getAppointments(garageId, this.selectedDate).subscribe({
      next: (appointments) => {
        this.appointments.set(appointments || []);
        this.loading.set(false);
      },
      error: () => this.loading.set(false)
    });
  }

  private getToday(): string {
    return new Date().toISOString().split('T')[0];
  }
}
