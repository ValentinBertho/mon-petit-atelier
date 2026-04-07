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
    appointmentConfirmationEmail: true,
    appointmentReminderJ1: true,
    appointmentReminderH2: true,
    appointmentCancellationNotifyGarage: true,
    appointmentCancellationSuggestSlots: true,
    quoteAutoSendOnCreation: false,
    quoteFollowupJ2: true,
    quoteFollowupJ5: true,
    invoiceAutoSendOnCreation: true,
    invoiceUnpaidReminderJ3: true,
    invoiceUnpaidReminderJ7: true,
    invoiceUnpaidReminderJ14: true,
    motReminderEnabled: true,
    motReminderDaysBefore: 30,
    maintenanceReminderEnabled: true,
    maintenanceReminderDaysBefore: 30,
    smsEnabled: false,
    smsReminderJ1: true,
    smsConfirmation: true
  };

  loading = false;
  saving = false;
  testEmailTarget = '';
  sendingTest: string | null = null;

  // Grouped toggle: quote followup (controls J2 + J5 together)
  get quoteFollowup(): boolean {
    return this.settings.quoteFollowupJ2 || this.settings.quoteFollowupJ5;
  }
  set quoteFollowup(val: boolean) {
    this.settings.quoteFollowupJ2 = val;
    this.settings.quoteFollowupJ5 = val;
  }

  // Grouped toggle: invoice unpaid reminders (controls J3 + J7 + J14 together)
  get invoiceUnpaidReminder(): boolean {
    return this.settings.invoiceUnpaidReminderJ3
      || this.settings.invoiceUnpaidReminderJ7
      || this.settings.invoiceUnpaidReminderJ14;
  }
  set invoiceUnpaidReminder(val: boolean) {
    this.settings.invoiceUnpaidReminderJ3 = val;
    this.settings.invoiceUnpaidReminderJ7 = val;
    this.settings.invoiceUnpaidReminderJ14 = val;
  }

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

  sendTestEmail(templateType: string): void {
    const garageId = this.authService.getGarageId();
    if (!garageId || !this.testEmailTarget.trim()) {
      this.toastService.error('Saisissez une adresse email de test.');
      return;
    }
    this.sendingTest = templateType;
    this.settingsService.sendTestEmail(garageId, templateType, this.testEmailTarget.trim()).subscribe({
      next: () => { this.sendingTest = null; this.toastService.success('Email de test envoyé.'); },
      error: () => { this.sendingTest = null; this.toastService.error('Erreur lors de l\'envoi de l\'email de test.'); }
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
