import { Component, OnInit, computed, inject, signal } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { AppointmentService } from '../../../core/services/appointment.service';
import { MechanicService } from '../../../core/services/mechanic.service';
import { AuthService } from '../../../core/services/auth.service';
import { Appointment } from '../../../core/models/appointment.model';
import { SpinnerComponent } from '../../../shared/components/spinner/spinner.component';
import { BadgeComponent } from '../../../shared/components/badge/badge.component';

interface MechanicBucket {
  mechanicName: string;
  initials: string;
  appointments: Appointment[];
}

@Component({
  selector: 'app-mechanic-planning',
  standalone: true,
  imports: [CommonModule, FormsModule, RouterLink, SpinnerComponent, BadgeComponent],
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
        initials: this.getInitials(mechanicName),
        appointments: appointments.sort((a, b) => a.startTime.localeCompare(b.startTime))
      }))
      .sort((a, b) => {
        if (a.mechanicName === 'Non assigné') return 1;
        if (b.mechanicName === 'Non assigné') return -1;
        return a.mechanicName.localeCompare(b.mechanicName);
      });
  });

  totalAppointments = computed(() => this.appointments().length);

  ngOnInit(): void {
    this.loadData();
  }

  loadData(): void {
    const garageId = this.authService.getGarageId();
    if (!garageId) return;

    this.loading.set(true);

    this.mechanicService.getMechanics(garageId).subscribe({
      next: (mechanics) => this.mechanics.set(mechanics || [])
    });

    this.appointmentService.getAppointments(garageId, this.selectedDate).subscribe({
      next: (appointments) => {
        this.appointments.set(appointments || []);
        this.loading.set(false);
      },
      error: () => this.loading.set(false)
    });
  }

  prevDay(): void {
    const d = new Date(this.selectedDate + 'T12:00:00');
    d.setDate(d.getDate() - 1);
    this.selectedDate = d.toISOString().split('T')[0];
    this.loadData();
  }

  nextDay(): void {
    const d = new Date(this.selectedDate + 'T12:00:00');
    d.setDate(d.getDate() + 1);
    this.selectedDate = d.toISOString().split('T')[0];
    this.loadData();
  }

  goToToday(): void {
    this.selectedDate = this.getToday();
    this.loadData();
  }

  isToday(): boolean {
    return this.selectedDate === this.getToday();
  }

  formatDateLabel(): string {
    const date = new Date(this.selectedDate + 'T12:00:00');
    return date.toLocaleDateString('fr-FR', {
      weekday: 'long',
      day: 'numeric',
      month: 'long',
      year: 'numeric'
    });
  }

  getStatusLabel(status: string): string {
    const map: Record<string, string> = {
      'PENDING': 'En attente',
      'CONFIRMED': 'Confirmé',
      'IN_PROGRESS': 'En cours',
      'COMPLETED': 'Terminé',
      'CANCELLED': 'Annulé',
    };
    return map[status] || status;
  }

  formatTime(dateStr: string): string {
    if (!dateStr) return '';
    try {
      const date = dateStr.includes('T') ? new Date(dateStr) : new Date('2000-01-01T' + dateStr);
      return date.toLocaleTimeString('fr-FR', { hour: '2-digit', minute: '2-digit' });
    } catch {
      return dateStr;
    }
  }

  private getInitials(name: string): string {
    if (name === 'Non assigné') return '?';
    return name
      .split(' ')
      .filter(w => w.length > 0)
      .map(w => w[0])
      .join('')
      .toUpperCase()
      .slice(0, 2);
  }

  private getToday(): string {
    return new Date().toISOString().split('T')[0];
  }
}
