import { Component, OnInit, inject } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { Router, RouterLink } from '@angular/router';
import { AdminService } from '../../../core/services/admin.service';
import { AuthService } from '../../../core/services/auth.service';
import { ConfirmDialogService } from '../../../shared/services/confirm-dialog.service';
import { ToastService } from '../../../shared/components/toast/toast.service';

@Component({
  selector: 'app-admin-users',
  standalone: true,
  imports: [CommonModule, FormsModule, RouterLink],
  templateUrl: './admin-users.component.html',
  styleUrl: './admin-users.component.scss'
})
export class AdminUsersComponent implements OnInit {
  private adminService = inject(AdminService);
  private authService = inject(AuthService);
  private confirmService = inject(ConfirmDialogService);
  private toastService = inject(ToastService);
  private router = inject(Router);

  users: any[] = [];
  filteredUsers: any[] = [];
  loading = true;
  searchQuery = '';
  roleFilter = '';
  actionError = '';
  impersonatingId: string | null = null;

  readonly roleLabels: Record<string, string> = {
    ADMIN: 'Administrateur',
    GARAGE_OWNER: 'Gérant',
    MECHANIC: 'Mécanicien',
    CLIENT: 'Client'
  };

  ngOnInit(): void {
    this.loadUsers();
  }

  loadUsers(): void {
    this.loading = true;
    this.adminService.getUsers().subscribe({
      next: (users) => {
        this.users = users;
        this.applyFilters();
        this.loading = false;
      },
      error: () => { this.loading = false; }
    });
  }

  applyFilters(): void {
    let result = [...this.users];
    if (this.roleFilter) {
      result = result.filter(u => u.role === this.roleFilter);
    }
    if (this.searchQuery.trim()) {
      const q = this.searchQuery.toLowerCase();
      result = result.filter(u =>
        (u.firstName + ' ' + u.lastName).toLowerCase().includes(q) ||
        (u.email && u.email.toLowerCase().includes(q))
      );
    }
    this.filteredUsers = result;
  }

  toggleStatus(user: any): void {
    this.actionError = '';
    this.adminService.toggleUserStatus(user.id).subscribe({
      next: (updated) => {
        const idx = this.users.findIndex(u => u.id === updated.id);
        if (idx !== -1) this.users[idx] = updated;
        this.applyFilters();
      },
      error: (err) => {
        this.actionError = err.error?.message || 'Impossible de modifier le statut de cet utilisateur.';
      }
    });
  }

  /**
   * Ouvre une session d'observation. La confirmation n'est pas cosmétique : l'admin change
   * réellement d'identité, et tout ce qu'il fera ensuite s'inscrira au nom de cet utilisateur.
   */
  async impersonate(user: any): Promise<void> {
    const confirmed = await this.confirmService.confirm(
      `Voir l'application en tant que ${user.firstName} ${user.lastName} ?\n\n` +
      `Vous quitterez votre session administrateur pendant 30 minutes. ` +
      `Les envois d'e-mails au client et les suppressions resteront bloqués, ` +
      `et chaque modification sera journalisée à votre nom.`
    );
    if (!confirmed) return;

    this.actionError = '';
    this.impersonatingId = user.id;
    this.authService.impersonate(user.id).subscribe({
      next: (session) => {
        this.impersonatingId = null;
        this.toastService.success(`Vous observez ${session.firstName} ${session.lastName}`);
        // Chaque rôle a son point d'entrée naturel : atterrir ailleurs donnerait une page vide.
        this.router.navigate([session.role === 'CLIENT' ? '/mon-espace' : '/dashboard']);
      },
      error: (err) => {
        this.impersonatingId = null;
        this.actionError = err.error?.message || "Impossible d'ouvrir une session sur ce compte.";
      }
    });
  }

  async deleteUser(user: any): Promise<void> {
    if (!await this.confirmService.confirm(`Supprimer l'utilisateur ${user.firstName} ${user.lastName} ?`)) return;
    this.actionError = '';
    this.adminService.deleteUser(user.id).subscribe({
      next: () => {
        this.users = this.users.filter(u => u.id !== user.id);
        this.applyFilters();
      },
      error: (err) => {
        this.actionError = err.error?.message || 'Suppression impossible pour cet utilisateur.';
      }
    });
  }
}
