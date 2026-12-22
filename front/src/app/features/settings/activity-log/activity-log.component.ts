import { Component, OnInit, inject } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { HttpClient, HttpParams } from '@angular/common/http';
import { AuthService } from '../../../core/services/auth.service';
import { ToastService } from '../../../shared/components/toast/toast.service';
import { SpinnerComponent } from '../../../shared/components/spinner/spinner.component';
import { environment } from '../../../../environments/environment';

export interface ActivityEntry {
  id: string;
  createdAt: string;
  action: string;
  entityType?: string;
  entityId?: string;
  actor?: string;
  detail?: string;
}

interface ActivityPage {
  content: ActivityEntry[];
  totalElements: number;
  totalPages: number;
  number: number;
}

/** Libellés des actions journalisées (util/AuditAction côté serveur). */
const ACTION_LABELS: Record<string, string> = {
  'QUOTE:CREATED': 'Devis créé',
  'QUOTE:DELETED': 'Devis supprimé',
  'QUOTE:SENT': 'Devis envoyé',
  'QUOTE:ACCEPTED': 'Devis accepté',
  'QUOTE:REFUSED': 'Devis refusé',
  'QUOTE:CANCELLED': 'Devis annulé',
  'QUOTE:STATUS_CHANGED': 'Statut du devis modifié',
  'INVOICE:CREATED': 'Facture en brouillon',
  'INVOICE:ISSUED': 'Facture émise',
  'INVOICE:CANCELLED': 'Facture annulée',
  'INVOICE:PAYMENT': 'Règlement encaissé',
  'INVOICE:PAYMENT_CANCELLED': 'Règlement annulé',
  'INVOICE:CASH_ARCHIVE': 'Archive des encaissements',
  'INVOICE:STATUS_CHANGED': 'Statut de la facture modifié',
  'CREDIT_NOTE:CREATED': 'Avoir créé',
  'REPAIR_ORDER:CREATED': 'OR créé',
  'REPAIR_ORDER:DELETED': 'OR supprimé',
  'REPAIR_ORDER:COMPLETED': 'OR terminé',
  'REPAIR_ORDER:INVOICED': 'OR facturé',
  'REPAIR_ORDER:CANCELLED': 'OR annulé',
  'REPAIR_ORDER:STATUS_CHANGED': 'Statut de l\'OR modifié',
  'CLIENT:CREATED': 'Client créé',
  'CLIENT:LINKED_TO_GARAGE': 'Client rattaché',
  'CLIENT:UPDATED': 'Fiche client modifiée',
  'CLIENT:ARCHIVED': 'Client archivé',
  'CLIENT:RESTORED': 'Client désarchivé',
  'CLIENT:IMPORTED': 'Fichier de clients importé',
  'CLIENT:IMPORT_CANCELLED': 'Import de clients annulé',
  'VEHICLE:CREATED': 'Véhicule créé',
  'VEHICLE:UPDATED': 'Véhicule modifié',
  'VEHICLE:ARCHIVED': 'Véhicule archivé',
  'VEHICLE:RESTORED': 'Véhicule désarchivé',
  'VEHICLE:DELETED': 'Véhicule supprimé',
  'VEHICLE:HEALTH_FINDING_RESOLVED': 'Point du carnet de santé traité',
  'GDPR:DATA_EXPORTED': 'Export RGPD',
  'GDPR:CONSENT_UPDATED': 'Consentements modifiés',
  'GDPR:CONSENT_WITHDRAWN': 'Consentements retirés',
  'GDPR:CLIENT_ANONYMIZED': 'Client anonymisé',
  'GDPR:EMAIL_UNSUBSCRIBED': 'Désinscription e-mail',
};

@Component({
  selector: 'app-activity-log',
  standalone: true,
  imports: [CommonModule, FormsModule, SpinnerComponent],
  templateUrl: './activity-log.component.html',
  styleUrl: './activity-log.component.scss'
})
export class ActivityLogComponent implements OnInit {
  private http = inject(HttpClient);
  private authService = inject(AuthService);
  private toastService = inject(ToastService);

  readonly categories = [
    { value: '', label: 'Toute l\'activité' },
    { value: 'INVOICE', label: 'Factures et règlements' },
    { value: 'CREDIT_NOTE', label: 'Avoirs' },
    { value: 'QUOTE', label: 'Devis' },
    { value: 'REPAIR_ORDER', label: 'Ordres de réparation' },
    { value: 'CLIENT', label: 'Clients' },
    { value: 'VEHICLE', label: 'Véhicules' },
    { value: 'GDPR', label: 'RGPD' },
  ];

  entries: ActivityEntry[] = [];
  category = '';
  page = 0;
  totalPages = 0;
  totalElements = 0;
  loading = true;

  ngOnInit(): void {
    this.load();
  }

  load(page = 0): void {
    const garageId = this.authService.getGarageId();
    if (!garageId) return;
    this.loading = true;
    let params = new HttpParams().set('page', page).set('size', 50);
    if (this.category) params = params.set('category', this.category);
    this.http.get<ActivityPage>(`${environment.apiUrl}/garages/${garageId}/activity`, { params })
      .subscribe({
        next: (data) => {
          this.entries = data.content;
          this.page = data.number;
          this.totalPages = data.totalPages;
          this.totalElements = data.totalElements;
          this.loading = false;
        },
        error: () => {
          this.loading = false;
          this.toastService.error('Impossible de charger le journal d\'activité.');
        }
      });
  }

  actionLabel(action: string): string {
    return ACTION_LABELS[action] ?? action;
  }

  actionTone(action: string): string {
    if (action.includes('DELETED') || action.includes('CANCELLED') || action.includes('ANONYMIZED')) return 'danger';
    if (action === 'INVOICE:PAYMENT' || action.includes('ACCEPTED') || action.includes('ISSUED')) return 'success';
    return 'neutral';
  }
}
