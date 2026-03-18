import { Component, OnInit, inject } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { AvailabilityService } from '../../../core/services/availability.service';
import { AuthService } from '../../../core/services/auth.service';
import { ToastService } from '../../../shared/components/toast/toast.service';
import { Availability } from '../../../core/models/appointment.model';

@Component({
  selector: 'app-availability-settings',
  standalone: true,
  imports: [CommonModule, FormsModule, RouterLink],
  templateUrl: './availability-settings.component.html',
  styleUrl: './availability-settings.component.scss'
})
export class AvailabilitySettingsComponent implements OnInit {
  private availabilityService = inject(AvailabilityService);
  private authService = inject(AuthService);
  private toastService = inject(ToastService);

  availabilities: Availability[] = [];
  loading = true;
  saving = false;
  error = '';
  success = '';

  daysOfWeek = ['MONDAY', 'TUESDAY', 'WEDNESDAY', 'THURSDAY', 'FRIDAY', 'SATURDAY', 'SUNDAY'];
  dayLabels: Record<string, string> = {
    MONDAY: 'Lundi',
    TUESDAY: 'Mardi',
    WEDNESDAY: 'Mercredi',
    THURSDAY: 'Jeudi',
    FRIDAY: 'Vendredi',
    SATURDAY: 'Samedi',
    SUNDAY: 'Dimanche'
  };
  dayAbbrevs: Record<string, string> = {
    MONDAY: 'Lun',
    TUESDAY: 'Mar',
    WEDNESDAY: 'Mer',
    THURSDAY: 'Jeu',
    FRIDAY: 'Ven',
    SATURDAY: 'Sam',
    SUNDAY: 'Dim'
  };

  ngOnInit(): void {
    this.loadAvailabilities();
  }

  private loadAvailabilities(): void {
    const garageId = this.authService.getGarageId();
    if (!garageId) {
      this.error = 'Garage introuvable. Reconnectez-vous puis reessayez.';
      this.loading = false;
      return;
    }

    this.loading = true;
    this.availabilityService.getAvailabilities(garageId).subscribe({
      next: (data) => {
        this.availabilities = this.daysOfWeek.map(day => {
          const existing = data.find(availability => availability.dayOfWeek === day);
          return existing ?? this.createDefaultAvailability(day);
        });
        this.loading = false;
      },
      error: () => {
        this.error = 'Impossible de charger les disponibilites.';
        this.loading = false;
      }
    });
  }

  getAvailabilityForDay(day: string): Availability | undefined {
    return this.availabilities.find(a => a.dayOfWeek === day);
  }

  toggleDay(day: string): void {
    const avail = this.ensureAvailabilityForDay(day);
    avail.active = !avail.active;
  }

  private ensureAvailabilityForDay(day: string): Availability {
    const existing = this.getAvailabilityForDay(day);
    if (existing) {
      return existing;
    }

    const availability = this.createDefaultAvailability(day);
    this.availabilities.push(availability);
    return availability;
  }

  private createDefaultAvailability(day: string): Availability {
    return {
      id: '',
      dayOfWeek: day,
      startTime: '08:00',
      endTime: '18:00',
      slotDurationMinutes: 30,
      active: false
    };
  }

  isActive(day: string): boolean {
    return this.getAvailabilityForDay(day)?.active ?? false;
  }

  getStartTime(day: string): string {
    return this.getAvailabilityForDay(day)?.startTime ?? '';
  }

  getEndTime(day: string): string {
    return this.getAvailabilityForDay(day)?.endTime ?? '';
  }

  getSlotDuration(day: string): number {
    return this.getAvailabilityForDay(day)?.slotDurationMinutes ?? 30;
  }

  formatTime(time: string): string {
    if (!time) return '';
    return time.substring(0, 5);
  }

  saveAvailabilities(): void {
    const garageId = this.authService.getGarageId();
    if (!garageId) {
      this.error = 'Garage introuvable. Reconnectez-vous puis reessayez.';
      return;
    }

    this.saving = true;
    this.error = '';
    this.success = '';

    this.availabilityService.saveAvailabilities(garageId, this.availabilities).subscribe({
      next: () => {
        this.saving = false;
        this.success = 'Disponibilites mises a jour avec succes.';
        setTimeout(() => this.success = '', 4000);
        this.toastService.success('Disponibilités enregistrées.');
      },
      error: (err) => {
        this.saving = false;
        this.error = err.error?.message || 'Erreur lors de la mise a jour.';
        this.toastService.error(err.error?.message || 'Erreur lors de la mise à jour.');
      }
    });
  }

  get activeDaysCount(): number {
    return this.availabilities.filter(a => a.active).length;
  }
}
