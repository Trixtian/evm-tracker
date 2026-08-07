import { ChangeDetectionStrategy, Component, computed, input, output } from '@angular/core';

export type SortDirection = 'asc' | 'desc';

/**
 * Minimal sort control for a table header: no background, no label, just the direction.
 *
 * The arrows are drawn dimmed while the column is inactive, so the affordance is visible
 * without the header turning into a row of buttons competing with the column names.
 */
@Component({
  selector: 'evm-sort-button',
  standalone: true,
  templateUrl: './evm-sort-button.component.html',
  styleUrl: './evm-sort-button.component.scss',
  changeDetection: ChangeDetectionStrategy.OnPush
})
export class EvmSortButtonComponent {
  /** Column name, used to build an accessible label. */
  readonly columnLabel = input.required<string>();
  readonly active = input(false);
  readonly direction = input<SortDirection>('asc');

  readonly sortRequested = output<void>();

  protected readonly ascending = computed(() => this.active() && this.direction() === 'asc');
  protected readonly descending = computed(() => this.active() && this.direction() === 'desc');

  protected readonly accessibleLabel = computed(() => {
    if (!this.active()) {
      return `Ordenar por ${this.columnLabel()}`;
    }
    return this.direction() === 'asc'
      ? `${this.columnLabel()}: orden ascendente. Tocar para invertir`
      : `${this.columnLabel()}: orden descendente. Tocar para invertir`;
  });

  /** Mirrors the ARIA sort state onto the button for assistive technology. */
  protected readonly ariaSort = computed(() => {
    if (!this.active()) {
      return 'none';
    }
    return this.direction() === 'asc' ? 'ascending' : 'descending';
  });
}
