import { Component, OnInit, inject } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { AutomationSettingsService, AutomationSettings } from '../../../core/services/automation-settings.service';
import { AuthService } from '../../../core/services/auth.service';
import { ToastService } from '../../../shared/components/toast/toast.service';

@Component({
  selector: 'app-automation-settings',
  standalone: true,
  imports: [CommonModule, FormsModule],
  templateUrl: './automation-settings.component.html',
  styleUrl: './automation-settings.component.scss'
})
export class AutomationSettingsComponent implements OnInit {
  private settingsService = inject(AutomationSettingsService);
  private authService = inject(AuthService);
  private toastService = inject(ToastService);

  settings: AutomationSettings = {
    sendAppointmentConfirmationEmail: true,
    sendAppointmentReminderJ1: true,
    sendAppointmentReminderH2: true,
    sendQuoteOnCreation: false,
    sendQuoteFollowup: true,
    sendInvoiceOnCreation: false,
    sendInvoiceUnpaidReminder: true,
    sendMotReminder: true,
    motReminderDaysBefore: 30,
    suggestSlotsOnClientCancel: true
  };

  loading = false;
  saving = false;

  ngOnInit(): void {
    this.loadSettings();
  }

  loadSettings(): void {
    const garageId = this.authService.getGarageId();
    if (!garageId) return;

    this.loading = true;
    this.settingsService.getSettings(garageId).subscribe({
      next: (s) => {
        this.settings = s;
        this.loading = false;
      },
      error: () => {
        this.loading = false;
      }
    });
  }

  save(): void {
    const garageId = this.authService.getGarageId();
    if (!garageId) return;

    this.saving = true;
    this.settingsService.updateSettings(garageId, this.settings).subscribe({
      next: (s) => {
        this.settings = s;
        this.saving = false;
        this.toastService.success('Paramètres enregistrés');
      },
      error: () => {
        this.saving = false;
        this.toastService.error('Erreur lors de la sauvegarde');
      }
    });
  }
}
