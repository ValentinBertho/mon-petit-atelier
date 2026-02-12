import { Component, OnInit, inject } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { AvailabilityService } from '../../../core/services/availability.service';
import { AuthService } from '../../../core/services/auth.service';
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
        this.availabilities = data;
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
    const avail = this.getAvailabilityForDay(day);
    if (avail) {
      avail.active = !avail.active;
    }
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
      },
      error: (err) => {
        this.saving = false;
        this.error = err.error?.message || 'Erreur lors de la mise a jour.';
      }
    });
  }

  get activeDaysCount(): number {
    return this.availabilities.filter(a => a.active).length;
  }
}
