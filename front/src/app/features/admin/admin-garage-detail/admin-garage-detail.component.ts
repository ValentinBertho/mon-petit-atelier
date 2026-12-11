import { Component, OnInit, inject } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { ActivatedRoute, RouterLink } from '@angular/router';
import { AdminService } from '../../../core/services/admin.service';
import { ToastService } from '../../../shared/components/toast/toast.service';
import { ConfirmDialogService } from '../../../shared/services/confirm-dialog.service';
import { SpinnerComponent } from '../../../shared/components/spinner/spinner.component';
import { AccountFollowUpComponent } from '../account-follow-up/account-follow-up.component';

@Component({
  selector: 'app-admin-garage-detail',
  standalone: true,
  imports: [CommonModule, FormsModule, RouterLink, SpinnerComponent, AccountFollowUpComponent],
  templateUrl: './admin-garage-detail.component.html',
  styleUrl: './admin-garage-detail.component.scss'
})
export class AdminGarageDetailComponent implements OnInit {
  private route = inject(ActivatedRoute);
  private adminService = inject(AdminService);
  private toast = inject(ToastService);
  private confirm = inject(ConfirmDialogService);

  garageId = '';
  garage: any = null;

  tab: 'suivi' | 'clients' | 'vehicles' = 'suivi';

  loadingClients = false;
  loadingVehicles = false;

  activeClients: any[] = [];
  archivedClients: any[] = [];
  activeVehicles: any[] = [];
  archivedVehicles: any[] = [];

  clientSearch = '';
  vehicleSearch = '';

  ngOnInit(): void {
    this.garageId = this.route.snapshot.paramMap.get('id') || '';
    if (!this.garageId) return;
    this.adminService.getGarage(this.garageId).subscribe({
      next: g => this.garage = g,
      error: () => this.toast.error('Garage introuvable')
    });
    this.loadClients();
    this.loadVehicles();
  }

  setTab(tab: 'suivi' | 'clients' | 'vehicles'): void {
    this.tab = tab;
  }

  // ── Clients ──────────────────────────────────────────────────────────
  loadClients(): void {
    this.loadingClients = true;
    this.adminService.getGarageClients(this.garageId).subscribe({
      next: list => { this.activeClients = list; this.loadingClients = false; },
      error: () => { this.loadingClients = false; this.toast.error('Erreur lors du chargement des clients'); }
    });
    this.adminService.getArchivedClients(this.garageId).subscribe({
      next: list => this.archivedClients = list,
      error: () => {}
    });
  }

  get filteredActiveClients(): any[] {
    return this.filterClients(this.activeClients);
  }
  get filteredArchivedClients(): any[] {
    return this.filterClients(this.archivedClients);
  }
  private filterClients(list: any[]): any[] {
    const q = this.clientSearch.trim().toLowerCase();
    if (!q) return list;
    return list.filter(c =>
      `${c.firstName || ''} ${c.lastName || ''} ${c.email || ''} ${c.phone || ''} ${c.city || ''}`
        .toLowerCase().includes(q));
  }

  async deleteClient(c: any): Promise<void> {
    const ok = await this.confirm.confirm({
      title: 'Supprimer ce client',
      message: `Anonymiser définitivement « ${c.firstName} ${c.lastName} » (RGPD) ? Les documents légaux (factures, devis) sont conservés mais rattachés à un client anonymisé. Action irréversible.`,
      confirmLabel: 'Supprimer', cancelLabel: 'Annuler', danger: true
    });
    if (!ok) return;
    this.adminService.deleteClient(this.garageId, c.id).subscribe({
      next: () => { this.toast.success('Client anonymisé'); this.loadClients(); },
      error: () => this.toast.error('Échec de la suppression du client')
    });
  }

  restoreClient(c: any): void {
    this.adminService.restoreClient(this.garageId, c.id).subscribe({
      next: () => { this.toast.success('Client restauré'); this.loadClients(); },
      error: () => this.toast.error('Échec de la restauration')
    });
  }

  // ── Véhicules ────────────────────────────────────────────────────────
  loadVehicles(): void {
    this.loadingVehicles = true;
    this.adminService.getGarageVehicles(this.garageId).subscribe({
      next: list => { this.activeVehicles = list; this.loadingVehicles = false; },
      error: () => { this.loadingVehicles = false; this.toast.error('Erreur lors du chargement des véhicules'); }
    });
    this.adminService.getArchivedVehicles(this.garageId).subscribe({
      next: list => this.archivedVehicles = list,
      error: () => {}
    });
  }

  get filteredActiveVehicles(): any[] {
    return this.filterVehicles(this.activeVehicles);
  }
  get filteredArchivedVehicles(): any[] {
    return this.filterVehicles(this.archivedVehicles);
  }
  private filterVehicles(list: any[]): any[] {
    const q = this.vehicleSearch.trim().toLowerCase();
    if (!q) return list;
    return list.filter(v =>
      `${v.registrationNumber || ''} ${v.brand || ''} ${v.model || ''} ${v.clientFullName || ''}`
        .toLowerCase().includes(q));
  }

  async deleteVehicle(v: any): Promise<void> {
    const ok = await this.confirm.confirm({
      title: 'Supprimer ce véhicule',
      message: `Supprimer définitivement le véhicule « ${v.registrationNumber || v.brand} » ? Action irréversible.`,
      confirmLabel: 'Supprimer', cancelLabel: 'Annuler', danger: true
    });
    if (!ok) return;
    this.adminService.deleteVehicle(this.garageId, v.id).subscribe({
      next: () => { this.toast.success('Véhicule supprimé'); this.loadVehicles(); },
      error: () => this.toast.error('Échec de la suppression du véhicule')
    });
  }

  restoreVehicle(v: any): void {
    this.adminService.restoreVehicle(this.garageId, v.id).subscribe({
      next: () => { this.toast.success('Véhicule restauré'); this.loadVehicles(); },
      error: () => this.toast.error('Échec de la restauration')
    });
  }
}
