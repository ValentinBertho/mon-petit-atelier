import { Component, OnInit, inject } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { HttpClient } from '@angular/common/http';
import { AuthService } from '../../../core/services/auth.service';
import { ClosureDayService } from '../../../core/services/closure-day.service';
import { Holiday } from '../../../core/models/appointment.model';
import { ToastService } from '../../../shared/components/toast/toast.service';
import { environment } from '../../../../environments/environment';
import { ConfirmDialogService } from '../../../shared/services/confirm-dialog.service';

interface ClosureDay {
  id?: string;
  closureDate: string;
  reason: string;
}

@Component({
  selector: 'app-closure-days',
  standalone: true,
  imports: [CommonModule, FormsModule, RouterLink],
  templateUrl: './closure-days.component.html',
  styleUrl: './closure-days.component.scss'
})
export class ClosureDaysComponent implements OnInit {
  private http = inject(HttpClient);
  private authService = inject(AuthService);
  private toastService = inject(ToastService);
  private confirmService = inject(ConfirmDialogService);
  private closureDayService = inject(ClosureDayService);
  private apiUrl = environment.apiUrl;

  closureDays: ClosureDay[] = [];
  holidays: Holiday[] = [];
  loading = true;
  error = '';
  success = '';

  // New closure day form
  newDate = '';
  newReason = '';

  ngOnInit(): void {
    this.loadClosureDays();
    const garageId = this.authService.getGarageId();
    if (garageId) this.closureDayService.getHolidays(garageId).subscribe({ next: holidays => this.holidays = holidays, error: () => {} });
  }

  setHolidayOpen(holiday: Holiday, open: boolean): void {
    const garageId = this.authService.getGarageId();
    if (!garageId) return;
    holiday.open = open;
    this.closureDayService.setHolidayOpen(garageId, holiday.key, open).subscribe({
      next: () => this.toastService.success(`${holiday.label} : ${open ? 'ouvert' : 'fermé'}.`),
      error: (err) => {
        holiday.open = !open;
        this.toastService.error(err.error?.message || 'La modification n\'a pas pu être enregistrée.');
      }
    });
  }

  private loadClosureDays(): void {
    const garageId = this.authService.getGarageId();
    if (!garageId) return;

    this.loading = true;
    this.http.get<ClosureDay[]>(`${this.apiUrl}/garages/${garageId}/closure-days`).subscribe({
      next: (data) => {
        this.closureDays = data;
        this.loading = false;
      },
      error: () => {
        this.loading = false;
      }
    });
  }

  addClosureDay(): void {
    if (!this.newDate) {
      this.error = 'Veuillez sélectionner une date.';
      return;
    }

    const garageId = this.authService.getGarageId();
    if (!garageId) return;

    this.error = '';
    this.success = '';

    const data = { closureDate: this.newDate, reason: this.newReason };

    this.http.post(`${this.apiUrl}/garages/${garageId}/closure-days`, data).subscribe({
      next: () => {
        this.newDate = '';
        this.newReason = '';
        this.success = 'Jour de fermeture ajouté.';
        this.toastService.success('Jour de fermeture ajouté.');
        this.loadClosureDays();
      },
      error: (err) => {
        this.error = err.error?.message || 'Erreur lors de l\'ajout.';
        this.toastService.error(err.error?.message || 'Erreur lors de l\'ajout.');
      }
    });
  }

  async deleteClosureDay(id: string): Promise<void> {
    if (!await this.confirmService.confirm('Supprimer ce jour de fermeture ?')) return;
    const garageId = this.authService.getGarageId();
    if (!garageId) return;

    this.http.delete(`${this.apiUrl}/garages/${garageId}/closure-days/${id}`).subscribe({
      next: () => { this.toastService.success('Jour de fermeture supprimé.'); this.loadClosureDays(); },
      error: () => this.toastService.error('Erreur lors de la suppression.')
    });
  }

  trackById = (i: number, item: any) => item?.id ?? i;
}
