import { Component, inject, OnInit, HostListener } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { HttpClient, HttpParams } from '@angular/common/http';
import { environment } from '../../../../environments/environment';
import { ToastService } from '../../../shared/components/toast/toast.service';
import { SpinnerComponent } from '../../../shared/components/spinner/spinner.component';

interface Preferences {
  preferredCommunicationChannel: string;
  emailTransactionalConsent: boolean;
  emailTransactionalConsentDate: string | null;
  marketingConsent: boolean;
  marketingConsentDate: string | null;
  pushConsent: boolean;
  pushConsentDate: string | null;
  smsConsent: boolean;
  smsConsentDate: string | null;
  analyticsConsent: boolean;
  analyticsConsentDate: string | null;
  consentDate: string | null;
  consentWithdrawnDate: string | null;
}

@Component({
  selector: 'app-portal-preferences',
  standalone: true,
  imports: [CommonModule, FormsModule, SpinnerComponent],
  templateUrl: './portal-preferences.component.html',
  styleUrl: './portal-preferences.component.scss'
})
export class PortalPreferencesComponent implements OnInit {
  private http = inject(HttpClient);
  private apiUrl = environment.apiUrl;
  private toastService = inject(ToastService);

  preferences: Preferences = {
    preferredCommunicationChannel: 'EMAIL',
    emailTransactionalConsent: true,
    emailTransactionalConsentDate: null,
    marketingConsent: false,
    marketingConsentDate: null,
    pushConsent: false,
    pushConsentDate: null,
    smsConsent: false,
    smsConsentDate: null,
    analyticsConsent: false,
    analyticsConsentDate: null,
    consentDate: null,
    consentWithdrawnDate: null
  };

  communicationChannels = [
    { value: 'EMAIL', label: 'Email', icon: '📧' },
    { value: 'SMS', label: 'SMS', icon: '💬' },
    { value: 'PHONE', label: 'Téléphone', icon: '📞' },
    { value: 'NONE', label: 'Aucun (urgences uniquement)', icon: '🔕' }
  ];

  consentTypes = [
    {
      key: 'emailTransactionalConsent' as keyof Preferences,
      dateKey: 'emailTransactionalConsentDate' as keyof Preferences,
      label: 'Emails transactionnels',
      description: 'Confirmations de rendez-vous, factures, rappels, statut de votre véhicule. Recommandé pour ne rien manquer.',
      mandatory: false
    },
    {
      key: 'marketingConsent' as keyof Preferences,
      dateKey: 'marketingConsentDate' as keyof Preferences,
      label: 'Communications marketing',
      description: 'Offres promotionnelles, actualités du garage et newsletters.',
      mandatory: false
    },
    {
      key: 'pushConsent' as keyof Preferences,
      dateKey: 'pushConsentDate' as keyof Preferences,
      label: 'Notifications push',
      description: 'Alertes en temps réel dans votre navigateur (statut véhicule, nouveau message).',
      mandatory: false
    },
    {
      key: 'smsConsent' as keyof Preferences,
      dateKey: 'smsConsentDate' as keyof Preferences,
      label: 'SMS',
      description: 'Rappels et confirmations par SMS sur votre mobile.',
      mandatory: false
    },
    {
      key: 'analyticsConsent' as keyof Preferences,
      dateKey: 'analyticsConsentDate' as keyof Preferences,
      label: 'Analytiques anonymes',
      description: 'Nous aider à améliorer le portail en partageant des données de navigation anonymisées.',
      mandatory: false
    }
  ];

  loading = false;
  saving = false;
  showExportDialog = false;
  showDeleteDialog = false;
  showWithdrawDialog = false;
  exportLoading = false;
  deleteLoading = false;
  deleteConfirmEmail = '';

  @HostListener('document:keydown.escape')
  onEscape(): void {
    if (this.showDeleteDialog) { this.showDeleteDialog = false; this.deleteConfirmEmail = ''; return; }
    if (this.showWithdrawDialog) { this.showWithdrawDialog = false; return; }
    if (this.showExportDialog) { this.showExportDialog = false; }
  }

  ngOnInit(): void {
    this.loadPreferences();
  }

  loadPreferences(): void {
    this.loading = true;
    this.http.get<Preferences>(`${this.apiUrl}/client-portal/preferences`).subscribe({
      next: (prefs) => { this.preferences = prefs; this.loading = false; },
      error: () => { this.loading = false; this.toastService.error('Erreur lors du chargement des préférences'); }
    });
  }

  getConsent(key: keyof Preferences): boolean {
    return this.preferences[key] as boolean;
  }

  getConsentDate(key: keyof Preferences): string | null {
    return this.preferences[key] as string | null;
  }

  toggleConsent(key: keyof Preferences, value: boolean): void {
    (this.preferences as any)[key] = value;
    this.saveConsents();
  }

  saveChannel(): void {
    this.savePreferences({ preferredCommunicationChannel: this.preferences.preferredCommunicationChannel });
  }

  saveConsents(): void {
    this.savePreferences({
      emailTransactionalConsent: this.preferences.emailTransactionalConsent,
      marketingConsent: this.preferences.marketingConsent,
      pushConsent: this.preferences.pushConsent,
      smsConsent: this.preferences.smsConsent,
      analyticsConsent: this.preferences.analyticsConsent
    });
  }

  private savePreferences(payload: Partial<Preferences>): void {
    this.saving = true;
    this.http.put(`${this.apiUrl}/client-portal/preferences`, payload).subscribe({
      next: (updated: any) => {
        this.preferences = { ...this.preferences, ...updated };
        this.saving = false;
        this.toastService.success('Préférences enregistrées.');
      },
      error: () => {
        this.saving = false;
        this.toastService.error('Erreur lors de la sauvegarde des préférences');
        this.loadPreferences();
      }
    });
  }

  exportData(): void {
    this.exportLoading = true;
    this.http.get(`${this.apiUrl}/client-portal/gdpr/export`).subscribe({
      next: (data) => {
        const blob = new Blob([JSON.stringify(data, null, 2)], { type: 'application/json' });
        const url = window.URL.createObjectURL(blob);
        const a = document.createElement('a');
        a.href = url;
        a.download = `mes-donnees-${new Date().toISOString().split('T')[0]}.json`;
        a.click();
        window.URL.revokeObjectURL(url);
        this.exportLoading = false;
        this.showExportDialog = false;
        this.toastService.success('Export téléchargé.');
      },
      error: () => {
        this.exportLoading = false;
        this.toastService.error('Erreur lors de l\'export des données');
      }
    });
  }

  withdrawConsent(): void {
    this.http.post(`${this.apiUrl}/client-portal/gdpr/withdraw-consent`, {}).subscribe({
      next: () => {
        this.showWithdrawDialog = false;
        this.toastService.success('Tous vos consentements ont été retirés.');
        this.loadPreferences();
      },
      error: () => { this.toastService.error('Erreur lors du retrait du consentement'); }
    });
  }

  deleteAccount(): void {
    const email = this.deleteConfirmEmail.trim();
    if (!email) {
      this.toastService.error('Veuillez saisir l\'adresse email de votre compte pour confirmer');
      return;
    }
    this.deleteLoading = true;
    const params = new HttpParams().set('confirmEmail', email);
    this.http.delete(`${this.apiUrl}/client-portal/gdpr/delete-account`, { params }).subscribe({
      next: () => {
        this.deleteLoading = false;
        this.toastService.success('Compte supprimé. Redirection...');
        setTimeout(() => window.location.href = '/login', 2000);
      },
      error: () => {
        this.deleteLoading = false;
        this.toastService.error('Erreur lors de la suppression du compte');
      }
    });
  }
}
