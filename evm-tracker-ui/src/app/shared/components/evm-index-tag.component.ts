import { DecimalPipe } from '@angular/common';
import { Component, Input } from '@angular/core';
import { TagModule } from 'primeng/tag';

const PARITY_THRESHOLD = 1;
const UNDEFINED_INDEX_PLACEHOLDER = '—';

/**
 * Traffic-light reading of a performance index.
 * An undefined index is shown neutral, never green or red, because it carries no judgement.
 */
@Component({
  selector: 'evm-index-tag',
  standalone: true,
  imports: [TagModule, DecimalPipe],
  template: `
    <p-tag [severity]="severity" [rounded]="true">
      <span class="font-semibold">{{ formattedIndex }}</span>
      <span class="ml-2 font-normal">{{ label }}</span>
    </p-tag>
  `
})
export class EvmIndexTagComponent {
  @Input({ required: true }) index: number | null = null;
  @Input({ required: true }) label = '';

  private readonly decimalPipe = new DecimalPipe('es');

  get severity(): 'success' | 'danger' | 'info' {
    if (this.index === null) {
      return 'info';
    }
    return this.index >= PARITY_THRESHOLD ? 'success' : 'danger';
  }

  get formattedIndex(): string {
    if (this.index === null) {
      return UNDEFINED_INDEX_PLACEHOLDER;
    }
    return this.decimalPipe.transform(this.index, '1.2-2') ?? UNDEFINED_INDEX_PLACEHOLDER;
  }
}
