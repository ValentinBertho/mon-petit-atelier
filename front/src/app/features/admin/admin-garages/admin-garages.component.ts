import { Component, OnInit, inject, HostListener } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { Router, RouterLink } from '@angular/router';
import { AdminService } from '../../../core/services/admin.service';
import { BadgeComponent, SpinnerComponent, CardComponent } from '../../../shared/components';
import { ToastService } from '../../../shared/components/toast/toast.service';
import { Garage } from '../../../core/models/garage.model';

@Component({
  selector: 'app-admin-garages',
  standalone: true,
  imports: [CommonModule, FormsModule, RouterLink, BadgeComponent, SpinnerComponent, CardComponent],
  templateUrl: './admin-garages.component.html',
  styleUrl: './admin-garages.component.scss'
})
export class AdminGaragesComponent implements OnInit {
  private adminService = inject(AdminService);
  private toastService = inject(ToastService);
  private router = inject(Router);

  garages: Garage[] = [];
  filteredGarages: Garage[] = [];
  loading = true;
  searchQuery = '';
  editingGarage: Garage | null = null;
  showForm = false;

  garageForm = {
    name: '',
    siret: '',
    addressLine1: '',
    addressLine2: '',
    zipCode: '',
    city: '',
    phone: '',
    email: '',
    description: '',
    garageType: 'AUTO',
    subscriptionPlan: 'STARTER'
  };

  // Module management
  moduleGarage: Garage | null = null;
  garageModules: { module: string; enabled: boolean; enabledAt: string | null }[] = [];
  modulesLoading = false;
  showModulesPanel = false;

  // Force-delete
  showDeleteModal = false;
  deleteTarget: Garage | null = null;
  deleteSummary: { active: boolean; counts: Record<string, number> } | null = null;
  deleteSummaryLoading = false;
  deleteConfirmName = '';
  deleting = false;

  private readonly deleteCountLabels: Record<string, string> = {
    clients: 'Clients',
    vehicles: 'Véhicules',
    appointments: 'Rendez-vous',
    repairOrders: 'Ordres de réparation',
    quotes: 'Devis',
    invoices: 'Factures',
    services: 'Prestations',
    staffUsers: 'Comptes (propriétaire / mécaniciens)'
  };

  @HostListener('document:keydown.escape')
  onEscape(): void {
    if (this.showDeleteModal) { this.closeDeleteModal(); return; }
    if (this.showModulesPanel) { this.closeModulesPanel(); return; }
    if (this.showForm) { this.closeForm(); }
  }

  ngOnInit(): void {
    this.loadGarages();
  }

  loadGarages(): void {
    this.loading = true;
    this.adminService.getGarages().subscribe({
      next: (garages) => {
        this.garages = garages;
        this.applyFilter();
        this.loading = false;
      },
      error: () => {
        this.toastService.error('Erreur lors du chargement des garages');
        this.loading = false;
      }
    });
  }

  applyFilter(): void {
    if (!this.searchQuery.trim()) {
      this.filteredGarages = [...this.garages];
      return;
    }

    const query = this.searchQuery.toLowerCase().trim();
    this.filteredGarages = this.garages.filter(g =>
      g.name?.toLowerCase().includes(query) ||
      g.siret?.toLowerCase().includes(query) ||
      g.city?.toLowerCase().includes(query) ||
      g.email?.toLowerCase().includes(query)
    );
  }

  openForm(garage?: Garage): void {
    if (garage) {
      this.editingGarage = garage;
      this.garageForm = {
        name: garage.name || '',
        siret: garage.siret || '',
        addressLine1: garage.addressLine1 || '',
        addressLine2: garage.addressLine2 || '',
        zipCode: garage.zipCode || '',
        city: garage.city || '',
        phone: garage.phone || '',
        email: garage.email || '',
        description: garage.description || '',
        garageType: garage.garageType || 'AUTO',
        subscriptionPlan: garage.subscriptionPlan || 'STARTER'
      };
    } else {
      this.editingGarage = null;
      this.garageForm = {
        name: '',
        siret: '',
        addressLine1: '',
        addressLine2: '',
        zipCode: '',
        city: '',
        phone: '',
        email: '',
        description: '',
        garageType: 'AUTO',
        subscriptionPlan: 'STARTER'
      };
    }
    this.showForm = true;
  }

  closeForm(): void {
    this.showForm = false;
    this.editingGarage = null;
  }

  saveGarage(): void {
    if (this.editingGarage) {
      this.adminService.updateGarage(this.editingGarage.id, this.garageForm).subscribe({
        next: () => {
          this.toastService.success('Garage mis à jour 🎉');
          this.loadGarages();
          this.closeForm();
        },
        error: () => {
          this.toastService.error('Erreur lors de la mise à jour');
        }
      });
    } else {
      this.adminService.createGarage(this.garageForm).subscribe({
        next: () => {
          this.toastService.success('Garage créé 🎉');
          this.loadGarages();
          this.closeForm();
        },
        error: () => {
          this.toastService.error('Erreur lors de la création');
        }
      });
    }
  }

  toggleStatus(garage: Garage): void {
    this.adminService.toggleGarageStatus(garage.id).subscribe({
      next: () => {
        this.toastService.success(garage.active ? 'Garage désactivé' : 'Garage activé');
        this.loadGarages();
      },
      error: () => {
        this.toastService.error('Erreur lors du changement de statut');
      }
    });
  }

  // ── Force-delete ───────────────────────────────────────────────────────

  openDeleteModal(garage: Garage): void {
    this.deleteTarget = garage;
    this.deleteConfirmName = '';
    this.deleteSummary = null;
    this.showDeleteModal = true;
    this.deleteSummaryLoading = true;
    this.adminService.getGarageDeletionSummary(garage.id).subscribe({
      next: (res) => {
        this.deleteSummary = { active: res.active, counts: res.counts || {} };
        this.deleteSummaryLoading = false;
      },
      error: () => {
        this.deleteSummaryLoading = false;
        this.toastService.error('Erreur lors du chargement des données associées');
      }
    });
  }

  closeDeleteModal(): void {
    this.showDeleteModal = false;
    this.deleteTarget = null;
    this.deleteSummary = null;
    this.deleteConfirmName = '';
  }

  get deleteConfirmValid(): boolean {
    return !!this.deleteTarget && this.deleteConfirmName.trim() === this.deleteTarget.name;
  }

  get deleteCountList(): { label: string; value: number }[] {
    if (!this.deleteSummary?.counts) return [];
    return Object.entries(this.deleteSummary.counts).map(([key, value]) => ({
      label: this.deleteCountLabels[key] || key,
      value: value as number
    }));
  }

  confirmForceDelete(): void {
    if (!this.deleteTarget || !this.deleteConfirmValid || this.deleting) return;
    this.deleting = true;
    this.adminService.forceDeleteGarage(this.deleteTarget.id, this.deleteConfirmName.trim()).subscribe({
      next: () => {
        this.toastService.success('Garage supprimé définitivement');
        this.deleting = false;
        this.closeDeleteModal();
        this.loadGarages();
      },
      error: (err) => {
        this.deleting = false;
        this.toastService.error(err?.error?.error || 'Erreur lors de la suppression forcée');
      }
    });
  }

  formatDate(dateStr: string): string {
    if (!dateStr) return '-';
    return new Date(dateStr).toLocaleDateString('fr-FR', {
      day: '2-digit',
      month: '2-digit',
      year: 'numeric'
    });
  }

  // ── Module management ──────────────────────────────────────────────────

  openModulesPanel(garage: Garage): void {
    this.moduleGarage = garage;
    this.showModulesPanel = true;
    this.loadModules(garage.id);
  }

  closeModulesPanel(): void {
    this.showModulesPanel = false;
    this.moduleGarage = null;
    this.garageModules = [];
  }

  loadModules(garageId: string): void {
    this.modulesLoading = true;
    this.adminService.getGarageModules(garageId).subscribe({
      next: (modules) => {
        this.garageModules = modules;
        this.modulesLoading = false;
      },
      error: () => {
        this.toastService.error('Erreur lors du chargement des modules');
        this.modulesLoading = false;
      }
    });
  }

  toggleModule(module: string, enabled: boolean): void {
    if (!this.moduleGarage) return;
    this.adminService.toggleGarageModule(this.moduleGarage.id, module, enabled).subscribe({
      next: () => {
        const m = this.garageModules.find(gm => gm.module === module);
        if (m) m.enabled = enabled;
        this.toastService.success(`Module ${this.getModuleLabel(module)} ${enabled ? 'activé' : 'désactivé'}`);
      },
      error: () => {
        this.toastService.error('Erreur lors de la modification du module');
        this.loadModules(this.moduleGarage!.id);
      }
    });
  }

  getModuleLabel(module: string): string {
    const labels: Record<string, string> = {
      'BOOKING': 'Prise de RDV',
      'COMMERCIAL': 'Devis / OR / Factures'
    };
    return labels[module] || module;
  }

  getModuleDescription(module: string): string {
    const descriptions: Record<string, string> = {
      'BOOKING': 'Agenda, rendez-vous en ligne, vue journée, rappels automatiques',
      'COMMERCIAL': 'Devis, ordres de réparation, factures, avoirs, catalogue pièces'
    };
    return descriptions[module] || '';
  }

  getGarageTypeLabel(type: string): string {
    const labels: Record<string, string> = {
      'AUTO': 'Auto',
      'MOTO': 'Moto',
      'CYCLE': 'Cycle',
      'MULTI': 'Multi'
    };
    return labels[type] || type;
  }
}
