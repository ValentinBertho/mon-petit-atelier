import { Component, inject, OnInit } from '@angular/core';
import { CommonModule } from '@angular/common';
import { Router, RouterLink } from '@angular/router';
import { NotificationService } from '../../core/services/notification.service';
import { Notification, notificationLink } from '../../core/models/notification.model';

@Component({
  selector: 'app-notifications',
  standalone: true,
  imports: [CommonModule, RouterLink],
  templateUrl: './notifications.component.html',
  styleUrl: './notifications.component.scss'
})
export class NotificationsComponent implements OnInit {
  private notificationService = inject(NotificationService);
  private router = inject(Router);

  notifications: Notification[] = [];
  loading = true;

  ngOnInit(): void {
    this.loadNotifications();
  }

  loadNotifications(): void {
    this.loading = true;
    this.notificationService.getNotifications().subscribe({
      next: (data) => {
        this.notifications = data;
        this.loading = false;
      },
      error: () => { this.loading = false; }
    });
  }

  /** Marque lue et ouvre la fiche concernée quand la notification en a une. */
  openNotification(notification: Notification): void {
    if (!notification.read) {
      this.notificationService.markAsRead(notification.id).subscribe(() => {
        notification.read = true;
      });
    }
    const link = notificationLink(notification);
    if (link) this.router.navigate(link);
  }

  markAllAsRead(): void {
    this.notificationService.markAllAsRead().subscribe(() => {
      this.notifications.forEach(n => n.read = true);
    });
  }

  get unreadCount(): number {
    return this.notifications.filter(n => !n.read).length;
  }

  getTypeIcon(type: string): string {
    switch (type) {
      case 'INVOICE_ISSUED':
      case 'INVOICE_SENT':
        return 'Facture';
      case 'REPAIR_ORDER_STATUS_CHANGED':
      case 'REPAIR_STARTED':
      case 'REPAIR_COMPLETED':
        return 'OR';
      case 'QUOTE_SENT':
      case 'QUOTE_EXPIRATION_REMINDER':
        return 'Devis';
      case 'APPOINTMENT_CONFIRMATION':
      case 'APPOINTMENT_REMINDER':
      case 'APPOINTMENT_CANCELLED':
      case 'APPOINTMENT_STATUS_CHANGED':
        return 'RDV';
      default:
        return 'Info';
    }
  }

  getTypeBadgeClass(type: string): string {
    if (type.startsWith('INVOICE')) return 'badge-invoice';
    if (type.startsWith('REPAIR')) return 'badge-repair';
    if (type.startsWith('QUOTE')) return 'badge-quote';
    if (type.startsWith('APPOINTMENT')) return 'badge-appointment';
    return 'badge-default';
  }

  formatDate(dateStr: string): string {
    if (!dateStr) return '';
    const date = new Date(dateStr);
    const now = new Date();
    const diffMs = now.getTime() - date.getTime();
    const diffMins = Math.floor(diffMs / 60000);
    const diffHours = Math.floor(diffMins / 60);
    const diffDays = Math.floor(diffHours / 24);

    if (diffMins < 1) return 'À l\'instant';
    if (diffMins < 60) return `Il y a ${diffMins} min`;
    if (diffHours < 24) return `Il y a ${diffHours}h`;
    if (diffDays === 1) return 'Hier';
    if (diffDays < 7) return `Il y a ${diffDays} jours`;
    return date.toLocaleDateString('fr-FR', { day: '2-digit', month: '2-digit', year: 'numeric' });
  }

  trackById = (i: number, item: any) => item?.id ?? i;
}
