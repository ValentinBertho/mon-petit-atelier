import { Component, ElementRef, EventEmitter, HostListener, Input, OnChanges, Output, SimpleChanges } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';

export interface SelectOption {
  id: string;
  label: string;
}

@Component({
  selector: 'app-searchable-select',
  standalone: true,
  imports: [CommonModule, FormsModule],
  templateUrl: './searchable-select.component.html',
  styleUrl: './searchable-select.component.scss'
})
export class SearchableSelectComponent implements OnChanges {
  @Input() options: SelectOption[] = [];
  @Input() value = '';
  @Input() placeholder = 'Rechercher un client…';
  @Output() valueChange = new EventEmitter<string>();

  search = '';
  isOpen = false;

  constructor(private elRef: ElementRef) {}

  ngOnChanges(changes: SimpleChanges): void {
    // If value cleared externally, reset search too
    if (changes['value'] && !this.value) {
      this.search = '';
    }
  }

  get selectedLabel(): string {
    return this.options.find(o => o.id === this.value)?.label || '';
  }

  get filtered(): SelectOption[] {
    const q = this.search.toLowerCase().trim();
    if (!q) return this.options;
    return this.options.filter(o => o.label.toLowerCase().includes(q));
  }

  get displayValue(): string {
    return this.isOpen ? this.search : (this.selectedLabel || '');
  }

  onInputFocus(): void {
    this.isOpen = true;
    this.search = '';
  }

  onInput(): void {
    this.isOpen = true;
  }

  select(option: SelectOption): void {
    this.value = option.id;
    this.search = '';
    this.isOpen = false;
    this.valueChange.emit(option.id);
  }

  clear(): void {
    this.value = '';
    this.search = '';
    this.valueChange.emit('');
  }

  @HostListener('document:click', ['$event'])
  onDocumentClick(event: MouseEvent): void {
    if (!this.elRef.nativeElement.contains(event.target)) {
      this.isOpen = false;
      this.search = '';
    }
  }

  trackById = (i: number, item: any) => item?.id ?? i;
}
