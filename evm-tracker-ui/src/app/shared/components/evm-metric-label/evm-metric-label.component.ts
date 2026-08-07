import {
  ChangeDetectionStrategy,
  Component,
  ElementRef,
  computed,
  inject,
  input,
  signal
} from '@angular/core';

import { EVM_GLOSSARY, EvmMetricDefinition, EvmMetricKey } from '../../evm-glossary';

/**
 * An EVM acronym with its full name attached.
 *
 * Opens on hover for a mouse, on tap for touch and on focus for a keyboard, because a
 * hover-only tooltip is invisible to half the people who need it most.
 */
@Component({
  selector: 'evm-metric-label',
  standalone: true,
  templateUrl: './evm-metric-label.component.html',
  styleUrl: './evm-metric-label.component.scss',
  changeDetection: ChangeDetectionStrategy.OnPush,
  host: {
    '(document:click)': 'onDocumentClick($event)',
    '(document:keydown.escape)': 'close()'
  }
})
export class EvmMetricLabelComponent {
  readonly metric = input.required<EvmMetricKey>();

  /** Overrides the acronym shown, for headers that need a longer caption. */
  readonly caption = input<string>('');

  /** Places the bubble above the trigger when there is no room below. */
  readonly placement = input<'below' | 'above'>('below');

  private readonly hostElement = inject(ElementRef<HTMLElement>);

  protected readonly open = signal(false);

  protected readonly definition = computed<EvmMetricDefinition>(() => EVM_GLOSSARY[this.metric()]);

  protected readonly visibleLabel = computed(() => this.caption() || this.definition().acronym);

  /** One line, both names of the same concept. No formula, no interpretation. */
  protected readonly fullName = computed(() => {
    const definition = this.definition();
    return `${definition.englishName} · ${definition.spanishName}`;
  });

  protected readonly tooltipId = computed(() => `evm-help-${this.metric().toLowerCase()}`);

  protected toggle(event: Event): void {
    event.stopPropagation();
    this.open.update((isOpen) => !isOpen);
  }

  protected show(): void {
    this.open.set(true);
  }

  protected close(): void {
    this.open.set(false);
  }

  /** A tooltip that only closes with its own trigger feels stuck. */
  protected onDocumentClick(event: MouseEvent): void {
    if (this.open() && !this.hostElement.nativeElement.contains(event.target as Node)) {
      this.close();
    }
  }
}
