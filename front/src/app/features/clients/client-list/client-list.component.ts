import { Component, OnInit, OnDestroy, inject, HostListener } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { Router, RouterLink } from '@angular/router';
import { Subject, debounceTime, distinctUntilChanged, switchMap, of } from 'rxjs';
import { ClientService } from '../../../core/services/client.service';
import { AuthService } from '../../../core/services/auth.service';
import { VehicleService } from '../../../core/services/vehicle.service';
import { Client } from '../../../core/models/client.model';
import { Vehicle } from '../../../core/models/vehicle.model';
import { CardComponent, SpinnerComponent } from '../../../shared/components';
import { ToastService } from '../../../shared/components/toast/toast.service';
import { CarSideComponent } from '../../../shared/illustrations/car-side.component';
import { StatTileComponent } from '../../../shared/illustrations/stat-tile.component';

export type FilterKey = 'all' | 'new_this_month' | 'vip' | 'to_follow_up' | 'outstanding';
export type SortKey = 'name' | 'recent' | 'vehicles';

@Component({
  selector: 'app-client-list',
  standalone: true,
  imports: [
    CommonModule,
    FormsModule,
    RouterLink,
    CardComponent,
    SpinnerComponent,
    CarSideComponent,
    StatTileComponent,
  ],
  templateUrl: './client-list.component.html',
  styleUrl: './client-list.component.scss'
})
export class ClientListComponent implements OnInit, OnDestroy {
  private clientService  = inject(ClientService);
  private authService    = inject(AuthService);
  private vehicleService = inject(VehicleService);
  private toastService   = inject(ToastService);
  private router         = inject(Router);

  // ── List state ────────────────────────────────────────────────────────────
  clients: Client[] = [];
  archivedClients: Client[] = [];
  showArchived  = false;
  loading       = true;
  loadingArchived = false;
  error         = '';
  searchQuery   = '';
  page          = 0;
  size          = 20;
  totalPages    = 0;
  totalElements = 0;
  isSearchMode  = false;

  // ── CRM split-view state ──────────────────────────────────────────────────
  selectedClient: Client | null = null;
  clientVehicles: Vehicle[]     = [];
  loadingVehicles               = false;
  activeFilter: FilterKey       = 'all';
  sortBy: SortKey               = 'name';
  showSortDropdown              = false;
  isDesktop                     = false;

  private searchSubject = new Subject<string>();
  private destroy$      = new Subject<void>();

  // ── Sort options label map ────────────────────────────────────────────────
  readonly sortLabels: Record<SortKey, string> = {
    name:     'Nom A→Z',
    recent:   'Récemment ajoutés',
    vehicles: 'Nb véhicules',
  };

  readonly sortKeys: SortKey[] = ['name', 'recent', 'vehicles'];

  // ── Filter definitions ────────────────────────────────────────────────────
  readonly filters: { key: FilterKey; label: string }[] = [
    { key: 'all',          label: 'Tous' },
    { key: 'new_this_month', label: 'Nouveaux ce mois' },
    { key: 'vip',          label: 'VIP' },
    { key: 'to_follow_up', label: 'À relancer' },
    { key: 'outstanding',  label: 'Impayés' },
  ];

  // ── Lifecycle ─────────────────────────────────────────────────────────────
  ngOnInit(): void {
    this.checkViewport();
    this.setupLiveSearch();
    this.loadClients();
  }

  ngOnDestroy(): void {
    this.destroy$.next();
    this.destroy$.complete();
  }

  @HostListener('window:resize')
  checkViewport(): void {
    this.isDesktop = window.innerWidth >= 1024;
    if (!this.isDesktop) {
      this.selectedClient = null;
    }
  }

  // ── Search ────────────────────────────────────────────────────────────────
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
          this.totalPages    = 1;
          this.totalElements = data.length;
          this.loading       = false;
        }
      },
      error: () => {
        this.error   = 'Erreur lors de la recherche.';
        this.loading = false;
      }
    });
  }

  onSearchInput(): void {
    this.searchSubject.next(this.searchQuery);
  }

  // ── Load ──────────────────────────────────────────────────────────────────
  loadClients(): void {
    const garageId = this.authService.getGarageId();
    if (!garageId) {
      this.error   = 'Aucun garage associé.';
      this.loading = false;
      return;
    }

    this.loading = true;
    this.error   = '';
    this.clientService.getClients(garageId, this.page, this.size).subscribe({
      next: (data) => {
        this.clients       = data.content || [];
        this.totalPages    = data.totalPages || 0;
        this.totalElements = data.totalElements || 0;
        this.loading       = false;
      },
      error: () => {
        this.error   = 'Impossible de charger la liste des clients.';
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

  // ── CRM: selection & rail ─────────────────────────────────────────────────
  selectClient(client: Client): void {
    if (!this.isDesktop) {
      this.router.navigate(['/clients', client.id]);
      return;
    }

    if (this.selectedClient?.id === client.id) {
      this.selectedClient = null;
      return;
    }

    this.selectedClient  = client;
    this.clientVehicles  = [];
    this.loadingVehicles = true;

    const garageId = this.authService.getGarageId();
    if (!garageId) { this.loadingVehicles = false; return; }

    this.vehicleService.getByClient(garageId, client.id).subscribe({
      next:  (v) => { this.clientVehicles = v || [];  this.loadingVehicles = false; },
      error: ()  => { this.loadingVehicles = false; },
    });
  }

  closeRail(): void {
    this.selectedClient = null;
  }

  // ── CRM: filters & sort ───────────────────────────────────────────────────
  setFilter(key: FilterKey): void {
    this.activeFilter   = key;
    this.selectedClient = null;
  }

  setSortBy(key: SortKey): void {
    this.sortBy          = key;
    this.showSortDropdown = false;
  }

  toggleSortDropdown(): void {
    this.showSortDropdown = !this.showSortDropdown;
  }

  get filteredClients(): Client[] {
    let list = [...this.clients];

    switch (this.activeFilter) {
      case 'new_this_month': {
        const now   = new Date();
        const year  = now.getFullYear();
        const month = now.getMonth();
        list = list.filter(c => {
          const d = new Date(c.createdAt);
          return d.getFullYear() === year && d.getMonth() === month;
        });
        break;
      }
      // vip / to_follow_up / outstanding need backend data — returns empty for now
      case 'vip':
      case 'to_follow_up':
      case 'outstanding':
        list = [];
        break;
    }

    switch (this.sortBy) {
      case 'name':
        list.sort((a, b) =>
          `${a.lastName}${a.firstName}`.localeCompare(`${b.lastName}${b.firstName}`));
        break;
      case 'recent':
        list.sort((a, b) =>
          new Date(b.createdAt).getTime() - new Date(a.createdAt).getTime());
        break;
      case 'vehicles':
        list.sort((a, b) => (b.vehicleCount || 0) - (a.vehicleCount || 0));
        break;
    }

    return list;
  }

  getFilterCount(key: FilterKey): number | null {
    if (key === 'all') return null;
    if (key === 'new_this_month') {
      const now = new Date();
      return this.clients.filter(c => {
        const d = new Date(c.createdAt);
        return d.getFullYear() === now.getFullYear() && d.getMonth() === now.getMonth();
      }).length;
    }
    return 0;
  }

  // ── Archive / restore ─────────────────────────────────────────────────────
  archiveClient(client: Client): void {
    const fullName = `${client.firstName} ${client.lastName}`;
    if (!confirm(`Archiver le client "${fullName}" ? Il sera masqué de votre liste et pourra être restauré.`)) return;

    const garageId = this.authService.getGarageId();
    if (!garageId) return;

    this.clientService.archiveClient(garageId, client.id).subscribe({
      next: () => {
        this.toastService.success('Client archivé');
        if (this.selectedClient?.id === client.id) this.selectedClient = null;
        this.loadClients();
      },
      error: () => this.toastService.error('Impossible d\'archiver ce client.'),
    });
  }

  toggleArchived(): void {
    this.showArchived = !this.showArchived;
    if (this.showArchived) this.loadArchivedClients();
  }

  loadArchivedClients(): void {
    const garageId = this.authService.getGarageId();
    if (!garageId) return;
    this.loadingArchived = true;
    this.clientService.getArchivedClients(garageId).subscribe({
      next:  (data) => { this.archivedClients = data || [];  this.loadingArchived = false; },
      error: ()     => { this.loadingArchived = false; },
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
      error: () => this.toastService.error('Impossible de restaurer ce client.'),
    });
  }

  // ── Helpers ───────────────────────────────────────────────────────────────
  getClientInitials(client: Client): string {
    const first = client.firstName?.charAt(0) || '';
    const last  = client.lastName?.charAt(0)  || '';
    return (first + last).toUpperCase() || '?';
  }

  getVehicleLabel(v: Vehicle): string {
    const parts = [v.brand, v.model].filter(Boolean);
    return parts.length ? parts.join(' ') : 'Véhicule';
  }

  getPageNumbers(): number[] {
    const pages: number[]  = [];
    const maxVisible       = 5;
    let start              = Math.max(0, this.page - Math.floor(maxVisible / 2));
    const end              = Math.min(this.totalPages, start + maxVisible);
    if (end - start < maxVisible) start = Math.max(0, end - maxVisible);
    for (let i = start; i < end; i++) pages.push(i);
    return pages;
  }
}
