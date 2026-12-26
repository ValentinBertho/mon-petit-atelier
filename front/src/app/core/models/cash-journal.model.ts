export interface CashTotals {
  invoices: number;
  creditNotes: number;
  salesHt: number;
  salesTva: number;
  salesTtc: number;
  payments: number;
  reversals: number;
  collected: number;
  collectedByMethod: Record<string, number>;
}

export interface CashArchive {
  createdAt: string;
  from: string;
  to: string;
  records: number;
  fileName: string;
  sha256: string;
}

export interface CashJournal {
  from: string;
  to: string;
  openedAt: string;
  /** Version du module d'encaissement, citée par l'attestation de l'éditeur. */
  moduleVersion: string;
  records: number;
  period: CashTotals;
  sinceOpening: CashTotals;
  /** Anomalies du journal ; vide quand tout concorde. */
  issues: string[];
  archives: CashArchive[];
}
