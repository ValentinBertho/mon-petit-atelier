import { Component, Input } from '@angular/core';
import { CommonModule } from '@angular/common';

@Component({
  selector: 'app-stat-card',
  standalone: true,
  imports: [CommonModule],
  templateUrl: './stat-card.component.html',
  styleUrls: ['./stat-card.component.scss']
})
export class StatCardComponent {
  @Input() label: string = '';
  @Input() value: string | number = '';
  @Input() icon?: string;
  @Input() iconColor?: 'primary' | 'secondary' | 'accent' | 'success' | 'warning' | 'danger';
  @Input() change?: number; // Percentage change
  @Input() trend?: 'up' | 'down';
  @Input() loading: boolean = false;

  get changeClass(): string {
    if (!this.change) return '';
    return this.change > 0 ? 'positive' : 'negative';
  }

  get trendIcon(): string {
    if (!this.trend) return '';
    return this.trend === 'up' ? '↑' : '↓';
  }
}
