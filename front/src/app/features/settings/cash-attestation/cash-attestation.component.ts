import { DatePipe, LowerCasePipe } from '@angular/common';
import { Component, OnInit, inject } from '@angular/core';
import { RouterLink } from '@angular/router';
import { forkJoin } from 'rxjs';
import { CASH_MODULE, CASH_MODULE_RELEASES } from '../../../core/legal/cash-module';
import { PUBLISHER, canIssueCashAttestation, formatSiren } from '../../../core/legal/publisher';
import { CashJournal } from '../../../core/models/cash-journal.model';
import { Garage } from '../../../core/models/garage.model';
import { AuthService } from '../../../core/services/auth.service';
import { CashJournalService } from '../../../core/services/cash-journal.service';
import { GarageService } from '../../../core/services/garage.service';

/**
 * Attestation individuelle de l'éditeur (modèle BOI-LETTRE-000242), préremplie pour l'atelier :
 * le premier volet est celui de l'éditeur, le second est à signer par l'atelier.
 */
@Component({
  selector: 'app-cash-attestation',
  standalone: true,
  imports: [DatePipe, LowerCasePipe, RouterLink],
  templateUrl: './cash-attestation.component.html',
  styleUrl: './cash-attestation.component.scss'
})
export class CashAttestationComponent implements OnInit {
  private garageService = inject(GarageService);
  private cashJournalService = inject(CashJournalService);
  private garageId = inject(AuthService).getGarageId()!;

  readonly publisher = PUBLISHER;
  readonly module = CASH_MODULE;
  readonly available = canIssueCashAttestation();
  readonly today = new Date();

  garage: Garage | null = null;
  journal: CashJournal | null = null;
  failed = false;

  ngOnInit(): void {
    if (this.available) this.load();
  }

  load(): void {
    this.failed = false;
    const today = this.isoDate(this.today);
    forkJoin({
      garage: this.garageService.getGarage(this.garageId),
      journal: this.cashJournalService.getJournal(this.garageId, today, today)
    }).subscribe({
      next: ({ garage, journal }) => { this.garage = garage; this.journal = journal; },
      error: () => (this.failed = true)
    });
  }

  /** Date de mise sur le marché de la version en service ; absente, l'attestation ne peut être faite. */
  get releaseDate(): string | null {
    return this.journal ? CASH_MODULE_RELEASES[this.journal.moduleVersion] ?? null : null;
  }

  get siren(): string {
    return formatSiren(this.publisher.siren);
  }

  get garageName(): string {
    const g = this.garage!;
    return g.legalForm ? `${g.name} (${g.legalForm})` : g.name;
  }

  /** « , SIRET …, adresse » : seulement ce que la fiche de l'atelier contient. */
  get garageDetails(): string {
    const g = this.garage!;
    const address = [g.addressLine1, g.addressLine2, [g.zipCode, g.city].filter(Boolean).join(' ')].filter(Boolean).join(', ');
    return [g.siret ? `SIRET ${g.siret}` : '', address].filter(Boolean).map(part => `, ${part}`).join('');
  }

  print(): void {
    window.print();
  }

  private isoDate(date: Date): string {
    return `${date.getFullYear()}-${String(date.getMonth() + 1).padStart(2, '0')}-${String(date.getDate()).padStart(2, '0')}`;
  }
}
