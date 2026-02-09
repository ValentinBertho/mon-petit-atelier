import { Component, OnInit, inject } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { HttpClient } from '@angular/common/http';
import { AuthService } from '../../../core/services/auth.service';
import { Availability } from '../../../core/models/appointment.model';
import { environment } from '../../../../environments/environment';

@Component({
  selector: 'app-availability-settings',
  standalone: true,
  imports: [CommonModule, FormsModule, RouterLink],
  templateUrl: './availability-settings.component.html',
  styleUrl: './availability-settings.component.scss'
})
export class AvailabilitySettingsComponent implements OnInit {
  private http = inject(HttpClient);
  private authService = inject(AuthService);
  private apiUrl = environment.apiUrl;

  availabilities: Availability[] = [];
  loading = true;
  saving = false;
  error = '';
  success = '';

  daysOfWeek = ['MONDAY', 'TUESDAY', 'WEDNESDAY', 'THURSDAY', 'FRIDAY', 'SATURDAY', 'SUNDAY'];
  dayLabels: { [key: string]: string } = {
    MONDAY: 'Lundi',
    TUESDAY: 'Mardi',
    WEDNESDAY: 'Mercredi',
    THURSDAY: 'Jeudi',
    FRIDAY: 'Vendredi',
    SATURDAY: 'Samedi',
    SUNDAY: 'Dimanche'
  };

  ngOnInit(): void {
    this.loadAvailabilities();
  }

  private loadAvailabilities(): void {
    const garageId = this.authService.getGarageId();
    if (!garageId) return;

    this.loading = true;
    this.http.get<Availability[]>(`${this.apiUrl}/garages/${garageId}/availabilities`).subscribe({
      next: (data) => {
        this.availabilities = data;
        this.loading = false;
      },
      error: () => {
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

  saveAvailabilities(): void {
    const garageId = this.authService.getGarageId();
    if (!garageId) return;

    this.saving = true;
    this.error = '';
    this.success = '';

    this.http.put(`${this.apiUrl}/garages/${garageId}/availabilities`, this.availabilities).subscribe({
      next: () => {
        this.saving = false;
        this.success = 'Disponibilites mises a jour avec succes.';
      },
      error: (err) => {
        this.saving = false;
        this.error = err.error?.message || 'Erreur lors de la mise a jour.';
      }
    });
  }
}
