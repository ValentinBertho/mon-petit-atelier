import { Component, OnInit, OnDestroy, inject } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { Subject, debounceTime, distinctUntilChanged, switchMap, of } from 'rxjs';
import { ClientService } from '../../../core/services/client.service';
import { AuthService } from '../../../core/services/auth.service';
import { Client } from '../../../core/models/client.model';
import { CardComponent, SpinnerComponent } from '../../../shared/components';
import { ToastService } from '../../../shared/components/toast/toast.service';

@Component({
  selector: 'app-client-list',
  standalone: true,
  imports: [CommonModule, FormsModule, RouterLink, CardComponent, SpinnerComponent],
  templateUrl: './client-list.component.html',
  styleUrl: './client-list.component.scss'
})
export class ClientListComponent implements OnInit, OnDestroy {
  private clientService = inject(ClientService);
  private authService = inject(AuthService);
  private toastService = inject(ToastService);

  clients: Client[] = [];
  archivedClients: Client[] = [];
  showArchived = false;
  loading = true;
  loadingArchived = false;
  error = '';
  searchQuery = '';
  page = 0;
  size = 20;
  totalPages = 0;
  totalElements = 0;
  isSearchMode = false;

  private searchSubject = new Subject<string>();
  private destroy$ = new Subject<void>();

  ngOnInit(): void {
    this.setupLiveSearch();
    this.loadClients();
  }

  ngOnDestroy(): void {
    this.destroy$.next();
    this.destroy$.complete();
  }

  private setupLiveSearch(): void {
    this.searchSubject.pipe(
      debounceTime(300),
      distinctUntilChanged(),
      switchMap((query) => {
        const garageId = this.authService.getGarageId();
        if (!garageId) return of([]);

        if (!query.trim()) {
          this.isSearchMode = false;
          this.page = 0;
          this.loadClients();
          return of(null);
        }

        this.loading = true;
        this.isSearchMode = true;
        return this.clientService.searchClients(garageId, query);
      })
    ).subscribe({
      next: (data) => {
        if (data !== null && Array.isArray(data)) {
          this.clients = data;
          this.totalPages = 1;
          this.totalElements = data.length;
          this.loading = false;
        }
      },
      error: () => {
        this.error = 'Erreur lors de la recherche.';
        this.loading = false;
      }
    });
  }

  onSearchInput(): void {
    this.searchSubject.next(this.searchQuery);
  }

  loadClients(): void {
    const garageId = this.authService.getGarageId();
    if (!garageId) {
      this.error = 'Aucun garage associe.';
      this.loading = false;
      return;
    }

    this.loading = true;
    this.error = '';
    this.clientService.getClients(garageId, this.page, this.size).subscribe({
      next: (data) => {
        this.clients = data.content || [];
        this.totalPages = data.totalPages || 0;
        this.totalElements = data.totalElements || 0;
        this.loading = false;
      },
      error: () => {
        this.error = 'Impossible de charger la liste des clients.';
        this.loading = false;
      }
    });
  }

  clearSearch(): void {
    this.searchQuery = '';
    this.isSearchMode = false;
    this.page = 0;
    this.loadClients();
  }

  goToPage(p: number): void {
    if (p < 0 || p >= this.totalPages) return;
    this.page = p;
    this.loadClients();
  }

  archiveClient(client: Client): void {
    const fullName = `${client.firstName} ${client.lastName}`;
    if (!confirm(`Archiver le client "${fullName}" ? Il sera masqué de votre liste et pourra être restauré.`)) return;

    const garageId = this.authService.getGarageId();
    if (!garageId) return;

    this.clientService.archiveClient(garageId, client.id).subscribe({
      next: () => {
        this.toastService.success('Client archivé');
        this.loadClients();
      },
      error: () => {
        this.toastService.error('Impossible d\'archiver ce client.');
      }
    });
  }

  toggleArchived(): void {
    this.showArchived = !this.showArchived;
    if (this.showArchived) {
      this.loadArchivedClients();
    }
  }

  loadArchivedClients(): void {
    const garageId = this.authService.getGarageId();
    if (!garageId) return;
    this.loadingArchived = true;
    this.clientService.getArchivedClients(garageId).subscribe({
      next: (data) => {
        this.archivedClients = data || [];
        this.loadingArchived = false;
      },
      error: () => {
        this.loadingArchived = false;
      }
    });
  }

  restoreClient(client: Client): void {
    const garageId = this.authService.getGarageId();
    if (!garageId) return;
    this.clientService.restoreClient(garageId, client.id).subscribe({
      next: () => {
        this.toastService.success('Client restauré');
        this.loadArchivedClients();
        this.loadClients();
      },
      error: () => {
        this.toastService.error('Impossible de restaurer ce client.');
      }
    });
  }

  getClientInitials(client: Client): string {
    const first = client.firstName?.charAt(0) || '';
    const last = client.lastName?.charAt(0) || '';
    return (first + last).toUpperCase() || '?';
  }

  getPageNumbers(): number[] {
    const pages: number[] = [];
    const maxVisible = 5;
    let start = Math.max(0, this.page - Math.floor(maxVisible / 2));
    const end = Math.min(this.totalPages, start + maxVisible);
    if (end - start < maxVisible) {
      start = Math.max(0, end - maxVisible);
    }
    for (let i = start; i < end; i++) {
      pages.push(i);
    }
    return pages;
  }
}
