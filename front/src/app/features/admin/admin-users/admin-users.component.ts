import { Component, OnInit, inject } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { AdminService } from '../../../core/services/admin.service';
import { ConfirmDialogService } from '../../../shared/services/confirm-dialog.service';

@Component({
  selector: 'app-admin-users',
  standalone: true,
  imports: [CommonModule, FormsModule, RouterLink],
  templateUrl: './admin-users.component.html',
  styleUrl: './admin-users.component.scss'
})
export class AdminUsersComponent implements OnInit {
  private adminService = inject(AdminService);
  private confirmService = inject(ConfirmDialogService);

  users: any[] = [];
  filteredUsers: any[] = [];
  loading = true;
  searchQuery = '';
  roleFilter = '';
  actionError = '';

  readonly roleLabels: Record<string, string> = {
    ADMIN: 'Administrateur',
    GARAGE_OWNER: 'Gerant',
    MECHANIC: 'Mecanicien',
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
