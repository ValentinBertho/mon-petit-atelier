import { Component, ElementRef, OnInit, inject } from '@angular/core';
import { CommonModule } from '@angular/common';
import { HttpErrorResponse } from '@angular/common/http';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { Subscription } from 'rxjs';
import {
  ClientImport, ClientImportColumn, ClientImportPreview, columnsToFields, countLabel, importFieldGroups
} from '../../../core/models/client-import.model';
import { AuthService } from '../../../core/services/auth.service';
import { ClientService } from '../../../core/services/client.service';
import { ToastService } from '../../../shared/components/toast/toast.service';
import { ConfirmDialogService } from '../../../shared/services/confirm-dialog.service';

const MAX_FILE_SIZE = 5 * 1024 * 1024;

/** Reprise d'un fichier de clients : choisir le fichier, relire, importer. Rien n'est enregistré avant le dernier bouton. */
@Component({
  selector: 'app-client-import',
  standalone: true,
  imports: [CommonModule, FormsModule, RouterLink],
  templateUrl: './client-import.component.html',
  styleUrl: './client-import.component.scss'
})
export class ClientImportComponent implements OnInit {
  private clientService = inject(ClientService);
  private authService = inject(AuthService);
  private toast = inject(ToastService);
  private confirmService = inject(ConfirmDialogService);
  private host = inject<ElementRef<HTMLElement>>(ElementRef);

  readonly bike = this.authService.isBikeWorkshop();
  readonly fieldGroups = importFieldGroups(this.authService.getCurrentUser()?.garageType);

  file: File | null = null;
  preview: ClientImportPreview | null = null;
  done: ClientImport | null = null;
  history: ClientImport[] = [];
  reading = false;
  importing = false;
  cancelling = false;
  dragging = false;
  showAllNotices = false;
  error = '';
  private pendingPreview?: Subscription;

  private get garageId(): string { return this.authService.getGarageId() ?? ''; }

  ngOnInit(): void {
    this.loadHistory();
  }

  private loadHistory(): void {
    this.clientService.getImports(this.garageId).subscribe({
      next: imports => this.history = imports,
      error: () => this.history = []
    });
  }

  onFileInput(event: Event): void {
    const input = event.target as HTMLInputElement;
    const file = input.files?.[0];
    // Rechoisir le même fichier après l'avoir corrigé doit relancer la lecture.
    input.value = '';
    if (file) this.open(file);
  }

  onDrop(event: DragEvent): void {
    event.preventDefault();
    this.dragging = false;
    const file = event.dataTransfer?.files?.[0];
    if (file && !this.reading) this.open(file);
  }

  open(file: File): void {
    this.error = '';
    if (file.size > MAX_FILE_SIZE) {
      this.error = 'Ce fichier dépasse 5 Mo. Gardez seulement la feuille des clients.';
      return;
    }
    this.file = file;
    this.done = null;
    this.showAllNotices = false;
    this.read();
  }

  onColumnChange(): void {
    if (this.preview) this.read(columnsToFields(this.preview.columns));
  }

  private read(fields?: string): void {
    if (!this.file) return;
    this.pendingPreview?.unsubscribe();
    this.reading = true;
    this.error = '';
    this.pendingPreview = this.clientService.previewImport(this.garageId, this.file, fields).subscribe({
      next: preview => {
        this.reading = false;
        this.preview = preview;
      },
      error: (err: HttpErrorResponse) => {
        this.reading = false;
        this.preview = null;
        this.error = this.messageOf(err, 'Le fichier n\'a pas pu être lu. Réessayez.');
      }
    });
  }

  reset(): void {
    this.pendingPreview?.unsubscribe();
    this.reading = false;
    this.file = null;
    this.preview = null;
    this.done = null;
    this.error = '';
    this.loadHistory();
  }

  get nothingToImport(): boolean {
    return !!this.preview?.ready && this.preview.newClients === 0 && this.preview.newVehicles === 0;
  }

  get canImport(): boolean {
    return !!this.preview?.ready && !this.nothingToImport && !this.reading && !this.importing;
  }

  get visibleNotices(): ClientImportPreview['notices'] {
    const notices = this.preview?.notices ?? [];
    return this.showAllNotices ? notices : notices.slice(0, 5);
  }

  count(clients: number, vehicles: number): string {
    return countLabel(clients, vehicles, this.bike);
  }

  trackColumn(_: number, column: ClientImportColumn): number { return column.index; }

  run(): void {
    if (!this.file || !this.preview || !this.canImport) return;
    this.importing = true;
    this.clientService.runImport(this.garageId, this.file, columnsToFields(this.preview.columns)).subscribe({
      next: result => {
        this.importing = false;
        this.done = result;
        this.preview = null;
        this.file = null;
        this.toast.success(`${this.count(result.clientsCreated, result.vehiclesCreated)} : import terminé.`);
        this.host.nativeElement.scrollIntoView();
      },
      error: (err: HttpErrorResponse) => {
        this.importing = false;
        this.error = this.messageOf(err, 'L\'import a échoué : rien n\'a été enregistré. Réessayez.');
      }
    });
  }

  async cancel(item: ClientImport): Promise<void> {
    const confirmed = await this.confirmService.confirm({
      title: 'Annuler cet import ?',
      message: `${this.count(item.clientsCreated, item.vehiclesCreated)} seront retirés, avec les corrections faites depuis. `
        + 'Les fiches déjà utilisées dans un rendez-vous, un devis, une réparation ou une facture sont gardées.',
      confirmLabel: 'Annuler l\'import',
      cancelLabel: 'Garder',
      danger: true
    });
    if (!confirmed) return;
    this.cancelling = true;
    this.clientService.cancelImport(this.garageId, item.id).subscribe({
      next: result => {
        this.cancelling = false;
        const kept = result.clientsKept + result.vehiclesKept > 0
          ? ` ${this.count(result.clientsKept, result.vehiclesKept)} déjà utilisés : gardés.` : '';
        this.toast.success(`Import annulé.${kept}`);
        this.reset();
      },
      error: (err: HttpErrorResponse) => {
        this.cancelling = false;
        if (err.status === 404 || err.status === 409) this.toast.error(this.messageOf(err, 'Import introuvable.'));
        this.loadHistory();
      }
    });
  }

  /** Fichier vide avec les bons titres, à remplir pour qui part d'un carnet papier. */
  downloadTemplate(): void {
    const titles = this.bike
      ? ['Nom', 'Prénom', 'Téléphone', 'E-mail', 'Adresse', 'Code postal', 'Ville', 'Marque', 'Modèle', 'N° de série']
      : ['Nom', 'Prénom', 'Téléphone', 'E-mail', 'Adresse', 'Code postal', 'Ville', 'Immatriculation', 'Marque', 'Modèle', 'Kilométrage', 'Prochain contrôle technique'];
    // BOM : sans lui, Excel lit mal les accents.
    const url = URL.createObjectURL(new Blob(['\uFEFF' + titles.join(';') + '\r\n'], { type: 'text/csv;charset=utf-8' }));
    const link = document.createElement('a');
    link.href = url;
    link.download = 'modele-clients.csv';
    link.click();
    URL.revokeObjectURL(url);
  }

  private messageOf(err: HttpErrorResponse, fallback: string): string {
    return err.status === 413 ? 'Ce fichier dépasse 5 Mo. Gardez seulement la feuille des clients.'
      : err.status >= 400 && err.status < 500 && err.error?.message ? err.error.message : fallback;
  }
}
