import { Component, Input } from '@angular/core';
import { CommonModule } from '@angular/common';

@Component({
  selector: 'app-card',
  standalone: true,
  imports: [CommonModule],
  templateUrl: './card.component.html',
  styleUrls: ['./card.component.scss']
})
export class CardComponent {
  @Input() hover: boolean = false;
  @Input() interactive: boolean = false;
  @Input() gradient: 'warm' | 'cool' | 'success' | null = null;
  @Input() padding: 'sm' | 'md' | 'lg' = 'md';
  @Input() noPadding: boolean = false;

  get cardClasses(): string[] {
    const classes = ['card'];

    if (this.hover) {
      classes.push('card-hover');
    }

    if (this.interactive) {
      classes.push('card-interactive');
    }

    if (this.gradient) {
      classes.push(`gradient-${this.gradient}`);
    }

    if (this.noPadding) {
      classes.push('no-padding');
    } else {
      classes.push(`padding-${this.padding}`);
    }

    return classes;
  }
}
