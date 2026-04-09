import { Directive, EventEmitter, HostListener, Output } from '@angular/core';

/**
 * Directive that emits swipeLeft/swipeRight events on horizontal touch swipe.
 * Usage: <div appSwipeAction (swipeLeft)="reveal()" (swipeRight)="hide()">
 */
@Directive({
  selector: '[appSwipeAction]',
  standalone: true,
})
export class SwipeActionDirective {
  @Output() swipeLeft = new EventEmitter<void>();
  @Output() swipeRight = new EventEmitter<void>();

  private startX = 0;
  private startY = 0;
  private readonly THRESHOLD = 48; // px minimum to trigger

  @HostListener('touchstart', ['$event'])
  onTouchStart(e: TouchEvent): void {
    this.startX = e.changedTouches[0].clientX;
    this.startY = e.changedTouches[0].clientY;
  }

  @HostListener('touchend', ['$event'])
  onTouchEnd(e: TouchEvent): void {
    const dx = e.changedTouches[0].clientX - this.startX;
    const dy = e.changedTouches[0].clientY - this.startY;
    // Only trigger if horizontal movement dominates and is large enough
    if (Math.abs(dx) > Math.abs(dy) * 1.5 && Math.abs(dx) > this.THRESHOLD) {
      dx < 0 ? this.swipeLeft.emit() : this.swipeRight.emit();
    }
  }
}
