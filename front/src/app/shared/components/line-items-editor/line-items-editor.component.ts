import { Component, Input, OnInit, inject } from '@angular/core';
import { CommonModule } from '@angular/common';
import { ReactiveFormsModule, FormBuilder, FormArray, Validators, FormsModule } from '@angular/forms';
import { WorkshopCatalogItem } from '../../../core/models/garage.model';
import { RepairOrderTemplate } from '../../../core/services/repair-order-template.service';

export interface LineItemsEditorConfig {
  /** Field name for unit price — 'unitPriceHt' (quote/invoice) or 'unitPrice' (repair-order) */
  priceField: 'unitPriceHt' | 'unitPrice';
}

@Component({
  selector: 'app-line-items-editor',
  standalone: true,
  imports: [CommonModule, ReactiveFormsModule, FormsModule],
  templateUrl: './line-items-editor.component.html',
  styleUrl: './line-items-editor.component.scss'
})
export class LineItemsEditorComponent implements OnInit {
  @Input() lines!: FormArray;
  @Input() catalogItems: WorkshopCatalogItem[] = [];
  @Input() templates: RepairOrderTemplate[] = [];
  @Input() defaultTvaRate = 20;
  @Input() tvaOptions: number[] = [20, 10, 5.5, 0];
  @Input() config: LineItemsEditorConfig = { priceField: 'unitPriceHt' };

  private fb = inject(FormBuilder);

  selectedCatalogItemId = '';
  selectedTemplateId = '';

  readonly lineTypeLabels = [
    { value: 'PART',  label: 'Pièce' },
    { value: 'LABOR', label: 'M.O.' },
    { value: 'OTHER', label: 'Autre' },
  ];

  ngOnInit(): void {}

  get priceField(): string { return this.config.priceField; }

  addLine(): void {
    this.lines.push(this.fb.group({
      description: ['', Validators.required],
      quantity: [1, [Validators.required, Validators.min(0.01)]],
      [this.priceField]: [0, [Validators.required, Validators.min(0)]],
      tvaRate: [this.defaultTvaRate, Validators.required],
      lineType: ['PART', Validators.required]
    }));
  }

  addFromCatalog(item: WorkshopCatalogItem): void {
    this.lines.push(this.fb.group({
      description: [item.name, Validators.required],
      quantity: [1, [Validators.required, Validators.min(0.01)]],
      [this.priceField]: [item.defaultPriceHt ?? 0, [Validators.required, Validators.min(0)]],
      tvaRate: [item.tvaRate ?? this.defaultTvaRate, Validators.required],
      lineType: [item.lineType || 'PART', Validators.required]
    }));
  }

  addSelectedCatalog(): void {
    const item = this.catalogItems.find(x => x.id === this.selectedCatalogItemId);
    if (!item) return;
    this.addFromCatalog(item);
    this.selectedCatalogItemId = '';
  }

  applyTemplate(): void {
    const tpl = this.templates.find(t => t.id === this.selectedTemplateId);
    if (!tpl) return;
    tpl.lines.forEach(l => this.lines.push(this.fb.group({
      description: [l.description, Validators.required],
      quantity: [l.quantity ?? 1, [Validators.required, Validators.min(0.01)]],
      [this.priceField]: [l.unitPrice ?? 0, [Validators.required, Validators.min(0)]],
      tvaRate: [l.tvaRate ?? this.defaultTvaRate, Validators.required],
      lineType: [l.lineType || 'PART', Validators.required]
    })));
    this.selectedTemplateId = '';
  }

  removeLine(index: number): void { this.lines.removeAt(index); }

  getLineHt(index: number): number {
    const l = this.lines.at(index);
    return (l.get('quantity')?.value || 0) * (l.get(this.priceField)?.value || 0);
  }

  getLineTtc(index: number): number {
    return this.getLineHt(index) * (1 + (this.lines.at(index).get('tvaRate')?.value || 0) / 100);
  }

  getTotalHt(): number { return this.lines.controls.reduce((s, _, i) => s + this.getLineHt(i), 0); }
  getTotalTtc(): number { return this.lines.controls.reduce((s, _, i) => s + this.getLineTtc(i), 0); }
  getTotalTva(): number { return this.getTotalTtc() - this.getTotalHt(); }

  trackByIndex = (i: number) => i;
}
