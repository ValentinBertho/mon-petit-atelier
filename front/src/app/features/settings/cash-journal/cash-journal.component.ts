import { CommonModule } from '@angular/common';
import { Component, OnInit, inject } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { canIssueCashAttestation } from '../../../core/legal/publisher';
import { CashJournal } from '../../../core/models/cash-journal.model';
import { AuthService } from '../../../core/services/auth.service';
import { CashJournalService } from '../../../core/services/cash-journal.service';
import { SpinnerComponent } from '../../../shared/components/spinner/spinner.component';
import { ToastService } from '../../../shared/components/toast/toast.service';

const METHOD_LABELS: Record<string, string> = {
  CB: 'Carte bancaire', ESPECES: 'Espèces', CHEQUE: 'Chèque', VIREMENT: 'Virement', INCONNU: 'Mode non précisé',
};

/** Totaux des encaissements, contrôle du journal et archive à garder en cas de contrôle fiscal. */
@Component({
  selector: 'app-cash-journal',
  standalone: true,
  imports: [CommonModule, FormsModule, RouterLink, SpinnerComponent],
  templateUrl: './cash-journal.component.html',
  styleUrl: './cash-journal.component.scss'
})
export class CashJournalComponent implements OnInit {
  private cashJournalService = inject(CashJournalService);
  private authService = inject(AuthService);
  private toastService = inject(ToastService);

  readonly thisYear = new Date().getFullYear();
  /** Caché tant que la société de l'éditeur n'est pas renseignée. */
  readonly attestationAvailable = canIssueCashAttestation();
  from = '';
  to = '';
  journal: CashJournal | null = null;
  loading = false;
  archiving = false;

  ngOnInit(): void {
    this.selectYear(this.thisYear);
  }

  /** L'année en cours s'arrête aujourd'hui : on ne présente pas un total qui a l'air définitif. */
  selectYear(year: number): void {
    this.from = `${year}-01-01`;
    this.to = year === this.thisYear ? this.today() : `${year}-12-31`;
    this.load();
  }

  isYear(year: number): boolean {
    return this.from === `${year}-01-01` && this.to === (year === this.thisYear ? this.today() : `${year}-12-31`);
  }

  get validPeriod(): boolean {
    return !!this.from && !!this.to && this.from <= this.to;
  }

  get methods(): { label: string; amount: number }[] {
    return Object.entries(this.journal?.period.collectedByMethod ?? {})
      .map(([method, amount]) => ({ label: METHOD_LABELS[method] ?? method, amount }))
      .filter(m => m.amount !== 0)
      .sort((a, b) => b.amount - a.amount);
  }

  load(): void {
    const garageId = this.authService.getGarageId();
    if (!garageId || !this.validPeriod) return;
    this.loading = true;
    this.cashJournalService.getJournal(garageId, this.from, this.to).subscribe({
      next: journal => { this.journal = journal; this.loading = false; },
      error: () => {
        this.journal = null;
        this.loading = false;
        this.toastService.error('Impossible de charger les encaissements.');
      }
    });
  }

  downloadArchive(): void {
    const garageId = this.authService.getGarageId();
    if (!garageId || !this.validPeriod || this.archiving) return;
    this.archiving = true;
    const fileName = `encaissements-${this.from}-au-${this.to}.zip`;
    this.cashJournalService.createArchive(garageId, this.from, this.to).subscribe({
      next: blob => {
        const url = URL.createObjectURL(blob);
        const link = document.createElement('a');
        link.href = url;
        link.download = fileName;
        link.click();
        URL.revokeObjectURL(url);
        this.archiving = false;
        this.toastService.success('Archive téléchargée. Gardez-la 6 ans avec votre comptabilité.');
        this.load();
      },
      error: () => {
        this.archiving = false;
        this.toastService.error('L\'archive n\'a pas pu être créée.');
      }
    });
  }

  private today(): string {
    const now = new Date();
    return `${now.getFullYear()}-${String(now.getMonth() + 1).padStart(2, '0')}-${String(now.getDate()).padStart(2, '0')}`;
  }
}
