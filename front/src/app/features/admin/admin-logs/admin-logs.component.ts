import { Component, OnInit, inject } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { AdminService } from '../../../core/services/admin.service';
import { SpinnerComponent } from '../../../shared/components/spinner/spinner.component';

@Component({
  selector: 'app-admin-logs',
  standalone: true,
  imports: [CommonModule, FormsModule, RouterLink, SpinnerComponent],
  templateUrl: './admin-logs.component.html',
  styleUrl: './admin-logs.component.scss'
})
export class AdminLogsComponent implements OnInit {
  private adminService = inject(AdminService);

  logs: any[] = [];
  loading = true;
  currentPage = 0;
  totalPages = 0;
  totalElements = 0;
  pageSize = 50;

  filterAction = '';
  filterUserId = '';

  ngOnInit(): void {
    this.loadLogs();
  }

  loadLogs(): void {
    this.loading = true;
    this.adminService.getAuditLogs(
      this.currentPage,
      this.pageSize,
      this.filterAction || undefined,
      this.filterUserId || undefined
    ).subscribe({
      next: (data) => {
        this.logs = data.content || [];
        this.totalPages = data.totalPages || 0;
        this.totalElements = data.totalElements || 0;
        this.loading = false;
      },
      error: () => { this.loading = false; }
    });
  }

  applyFilters(): void {
    this.currentPage = 0;
    this.loadLogs();
  }

  resetFilters(): void {
    this.filterAction = '';
    this.filterUserId = '';
    this.currentPage = 0;
    this.loadLogs();
  }

  goToPage(page: number): void {
    if (page < 0 || page >= this.totalPages) return;
    this.currentPage = page;
    this.loadLogs();
  }

  formatDate(dateStr: string): string {
    if (!dateStr) return '-';
    return new Date(dateStr).toLocaleString('fr-FR', {
      day: '2-digit', month: '2-digit', year: 'numeric',
      hour: '2-digit', minute: '2-digit', second: '2-digit'
    });
  }

  getActionBadgeClass(action: string): string {
    if (!action) return 'badge-info';
    const a = action.toUpperCase();
    if (a.includes('LOGIN_FAILED') || a.includes('DELETE') || a.includes('CANCEL') || a.includes('ERROR')) return 'badge-danger';
    if (a.includes('LOGIN') || a.includes('CREATE') || a.includes('REGISTER')) return 'badge-success';
    if (a.includes('UPDATE') || a.includes('CHANGE') || a.includes('APPROVE')) return 'badge-warning';
    return 'badge-info';
  }

  get pages(): number[] {
    const start = Math.max(0, this.currentPage - 2);
    const end = Math.min(this.totalPages, start + 5);
    return Array.from({ length: end - start }, (_, i) => start + i);
  }
}
