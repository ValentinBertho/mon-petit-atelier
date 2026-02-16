import { Component, inject, OnInit } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { HttpClient } from '@angular/common/http';
import { environment } from '../../../../environments/environment';

interface Preferences {
  preferredCommunicationChannel: string;
  marketingConsent: boolean;
  marketingConsentDate: string | null;
  consentDate: string | null;
  consentWithdrawnDate: string | null;
}

@Component({
  selector: 'app-portal-preferences',
  standalone: true,
  imports: [CommonModule, FormsModule],
  templateUrl: './portal-preferences.component.html',
  styleUrl: './portal-preferences.component.scss'
})
export class PortalPreferencesComponent implements OnInit {
  private http = inject(HttpClient);
  private apiUrl = environment.apiUrl;

  preferences: Preferences = {
    preferredCommunicationChannel: 'EMAIL',
    marketingConsent: false,
    marketingConsentDate: null,
    consentDate: null,
    consentWithdrawnDate: null
  };

  communicationChannels = [
    { value: 'EMAIL', label: 'Email', icon: '📧' },
    { value: 'SMS', label: 'SMS', icon: '💬' },
    { value: 'PHONE', label: 'Téléphone', icon: '📞' },
    { value: 'NONE', label: 'Aucun (urgences uniquement)', icon: '🔕' }
  ];

  loading = false;
  success = false;
  error = '';

  showExportDialog = false;
  showDeleteDialog = false;
  exportLoading = false;
  deleteLoading = false;
  deleteConfirmText = '';

  ngOnInit(): void {
    this.loadPreferences();
  }

  loadPreferences(): void {
    this.loading = true;
    this.http.get<Preferences>(`${this.apiUrl}/client-portal/preferences`).subscribe({
      next: (prefs) => {
        this.preferences = prefs;
        this.loading = false;
      },
      error: () => {
        this.loading = false;
        this.error = 'Erreur lors du chargement des préférences';
      }
    });
  }

  savePreferences(): void {
    this.loading = true;
    this.success = false;
    this.error = '';

    this.http.put(`${this.apiUrl}/client-portal/preferences`, {
      preferredCommunicationChannel: this.preferences.preferredCommunicationChannel,
      marketingConsent: this.preferences.marketingConsent
    }).subscribe({
      next: () => {
        this.loading = false;
        this.success = true;
        setTimeout(() => this.success = false, 3000);
        this.loadPreferences(); // Reload to get updated dates
      },
      error: () => {
        this.loading = false;
        this.error = 'Erreur lors de la sauvegarde des préférences';
      }
    });
  }

  exportData(): void {
    this.exportLoading = true;
    this.http.get(`${this.apiUrl}/client-portal/gdpr/export`).subscribe({
      next: (data) => {
        // Download as JSON file
        const blob = new Blob([JSON.stringify(data, null, 2)], { type: 'application/json' });
        const url = window.URL.createObjectURL(blob);
        const a = document.createElement('a');
        a.href = url;
        a.download = `mes-donnees-${new Date().toISOString().split('T')[0]}.json`;
        a.click();
        window.URL.revokeObjectURL(url);

        this.exportLoading = false;
        this.showExportDialog = false;
      },
      error: () => {
        this.exportLoading = false;
        this.error = 'Erreur lors de l\'export des données';
      }
    });
  }

  withdrawConsent(): void {
    if (!confirm('Êtes-vous sûr de vouloir retirer votre consentement ? Vous ne recevrez plus de communications.')) {
      return;
    }

    this.http.post(`${this.apiUrl}/client-portal/gdpr/withdraw-consent`, {}).subscribe({
      next: () => {
        alert('Consentement retiré avec succès');
        this.loadPreferences();
      },
      error: () => {
        this.error = 'Erreur lors du retrait du consentement';
      }
    });
  }

  deleteAccount(): void {
    if (this.deleteConfirmText !== 'SUPPRIMER') {
      this.error = 'Veuillez taper SUPPRIMER pour confirmer';
      return;
    }

    this.deleteLoading = true;
    this.http.delete(`${this.apiUrl}/client-portal/gdpr/delete-account`).subscribe({
      next: (response: any) => {
        this.deleteLoading = false;
        alert(response.message);
        // Redirect to login or home after account deletion
        window.location.href = '/login';
      },
      error: () => {
        this.deleteLoading = false;
        this.error = 'Erreur lors de la suppression du compte';
      }
    });
  }
}
