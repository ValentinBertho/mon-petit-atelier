import { Component, Input } from '@angular/core';
import { CommonModule } from '@angular/common';

@Component({
  selector: 'app-spinner',
  standalone: true,
  imports: [CommonModule],
  templateUrl: './spinner.component.html',
  styleUrls: ['./spinner.component.scss']
})
export class SpinnerComponent {
  @Input() size: 'sm' | 'md' | 'lg' = 'md';
  @Input() message?: string;
  @Input() center: boolean = false;

  readonly rows = Array(5).fill(0);

  get spinnerClass(): string {
    let classes = 'spinner';
    if (this.size === 'sm') classes += ' spinner-sm';
    if (this.size === 'lg') classes += ' spinner-lg';
    return classes;
  }

  get containerClass(): string {
    return this.center ? 'loading' : '';
  }
}
