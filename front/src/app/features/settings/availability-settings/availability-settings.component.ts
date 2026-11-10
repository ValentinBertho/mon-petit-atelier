import { Component, OnInit, inject } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { AvailabilityService } from '../../../core/services/availability.service';
import { AuthService } from '../../../core/services/auth.service';
import { ToastService } from '../../../shared/components/toast/toast.service';
import { Availability } from '../../../core/models/appointment.model';
import { forkJoin, of } from 'rxjs';
import { map } from 'rxjs/operators';

interface TimeWindow {
  id: string;        // empty string = not yet saved
  startTime: string;
  endTime: string;
  slotDurationMinutes: number;
  maxConcurrentAppointments: number;
}

interface DayConfig {
  dayOfWeek: string;
  active: boolean;
  windows: TimeWindow[];
  deletedIds: string[];  // IDs to delete on save
}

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

  days: DayConfig[] = [];
  loading = true;
  saving = false;
  error = '';
  success = '';

  readonly daysOfWeek = ['MONDAY', 'TUESDAY', 'WEDNESDAY', 'THURSDAY', 'FRIDAY', 'SATURDAY', 'SUNDAY'];
  readonly dayLabels: Record<string, string> = {
    MONDAY: 'Lundi', TUESDAY: 'Mardi', WEDNESDAY: 'Mercredi',
    THURSDAY: 'Jeudi', FRIDAY: 'Vendredi', SATURDAY: 'Samedi', SUNDAY: 'Dimanche'
  };
  readonly dayAbbrevs: Record<string, string> = {
    MONDAY: 'Lun', TUESDAY: 'Mar', WEDNESDAY: 'Mer',
    THURSDAY: 'Jeu', FRIDAY: 'Ven', SATURDAY: 'Sam', SUNDAY: 'Dim'
  };

  ngOnInit(): void {
    this.loadAvailabilities();
  }

  private loadAvailabilities(): void {
    const garageId = this.authService.getGarageId();
    if (!garageId) {
      this.error = 'Garage introuvable. Reconnectez-vous puis réessayez.';
      this.loading = false;
      return;
    }

    this.loading = true;
    this.availabilityService.getAvailabilities(garageId).subscribe({
      next: (data) => {
        this.days = this.daysOfWeek.map(day => {
          const dayAvailabilities = data.filter(a => a.dayOfWeek === day);
          if (dayAvailabilities.length === 0) {
            return {
              dayOfWeek: day,
              active: false,
              windows: [{ id: '', startTime: '08:00', endTime: '12:00', slotDurationMinutes: 30, maxConcurrentAppointments: 1 }],
              deletedIds: []
            };
          }
          return {
            dayOfWeek: day,
            active: true,
            windows: dayAvailabilities.map(a => ({
              id: a.id || '',
              startTime: a.startTime,
              endTime: a.endTime,
              slotDurationMinutes: a.slotDurationMinutes,
              maxConcurrentAppointments: a.maxConcurrentAppointments ?? 1
            })),
            deletedIds: []
          };
        });
        this.loading = false;
      },
      error: () => {
        this.error = 'Impossible de charger les disponibilites.';
        this.loading = false;
      }
    });
  }

  toggleDay(day: DayConfig): void {
    day.active = !day.active;
    if (day.active && day.windows.length === 0) {
      day.windows.push({ id: '', startTime: '08:00', endTime: '18:00', slotDurationMinutes: 30, maxConcurrentAppointments: 1 });
    }
  }

  addWindow(day: DayConfig): void {
    // Default: afternoon slot (14:00–18:00) if morning already exists
    const lastEnd = day.windows.length > 0 ? day.windows[day.windows.length - 1].endTime : '08:00';
    const defaultStart = lastEnd >= '12:00' ? '14:00' : lastEnd;
    day.windows.push({ id: '', startTime: defaultStart, endTime: '18:00', slotDurationMinutes: 30, maxConcurrentAppointments: 1 });
  }

  removeWindow(day: DayConfig, index: number): void {
    const window = day.windows[index];
    if (window.id) {
      day.deletedIds.push(window.id);
    }
    day.windows.splice(index, 1);
    if (day.windows.length === 0) {
      day.active = false;
    }
  }

  saveAvailabilities(): void {
    const garageId = this.authService.getGarageId();
    if (!garageId) {
      this.error = 'Garage introuvable. Reconnectez-vous puis réessayez.';
      return;
    }

    this.saving = true;
    this.error = '';
    this.success = '';

    const requests: any[] = [];

    for (const day of this.days) {
      // Delete removed windows
      for (const id of day.deletedIds) {
        requests.push(this.availabilityService.deleteAvailability(garageId, id));
      }

      if (!day.active) {
        // Delete all windows for inactive days
        for (const window of day.windows) {
          if (window.id) {
            requests.push(this.availabilityService.deleteAvailability(garageId, window.id));
          }
        }
        continue;
      }

      // Active day: upsert each window
      for (const window of day.windows) {
        const payload = {
          dayOfWeek: day.dayOfWeek,
          startTime: window.startTime,
          endTime: window.endTime,
          slotDurationMinutes: window.slotDurationMinutes,
          maxConcurrentAppointments: Math.max(1, window.maxConcurrentAppointments || 1)
        };
        if (window.id) {
          requests.push(this.availabilityService.updateAvailability(garageId, window.id, payload));
        } else {
          requests.push(
            this.availabilityService.createAvailability(garageId, payload).pipe(
              map(created => { window.id = created.id || ''; return created; })
            )
          );
        }
      }
    }

    if (requests.length === 0) {
      this.saving = false;
      this.toastService.success('Disponibilités enregistrées.');
      return;
    }

    forkJoin(requests).subscribe({
      next: () => {
        this.saving = false;
        // Reset deletedIds after successful save
        this.days.forEach(d => d.deletedIds = []);
        this.toastService.success('Disponibilités enregistrées.');
        this.success = 'Disponibilités mises à jour avec succès.';
        setTimeout(() => this.success = '', 4000);
      },
      error: (err) => {
        this.saving = false;
        this.error = err.error?.message || 'Erreur lors de la mise a jour.';
        this.toastService.error(err.error?.message || 'Erreur lors de la mise à jour.');
      }
    });
  }

  get activeDaysCount(): number {
    return this.days.filter(d => d.active).length;
  }

  // Legacy helper methods kept for template compatibility
  isActive(dayOfWeek: string): boolean {
    return this.days.find(d => d.dayOfWeek === dayOfWeek)?.active ?? false;
  }

  trackById = (i: number, item: any) => item?.id ?? i;
  trackByIndex = (i: number) => i;
}
