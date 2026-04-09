import { Component, Input } from '@angular/core';
import { CommonModule } from '@angular/common';

export type BadgeVariant =
  | 'pending' | 'confirmed' | 'in-progress' | 'completed' | 'cancelled'
  | 'draft' | 'sent' | 'accepted' | 'refused' | 'expired'
  | 'issued' | 'paid' | 'overdue' | 'partially-paid'
  | 'invoiced' | 'waiting-parts' | 'open'
  | 'success' | 'warning' | 'danger' | 'info' | 'default';

@Component({
  selector: 'app-badge',
  standalone: true,
  imports: [CommonModule],
  templateUrl: './badge.component.html',
  styleUrls: ['./badge.component.scss']
})
export class BadgeComponent {
  @Input() variant: BadgeVariant = 'default';
  @Input() status?: string; // For automatic mapping from backend status

  get badgeClass(): string {
    const statusToUse = this.status || this.variant;
    return `badge badge-${statusToUse.toLowerCase().replace(/_/g, '-')}`;
  }
}
