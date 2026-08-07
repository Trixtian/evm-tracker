import { ChangeDetectionStrategy, Component, input } from '@angular/core';

/**
 * One record rendered as a collapsible card, used instead of a table row on small screens.
 *
 * Built on native <details>/<summary>: the browser already knows how to open, close, expose
 * the state to assistive technology and respond to the keyboard, so there is no state to
 * keep here and nothing to get out of sync while scrolling a long list.
 *
 * The caller projects its own field rows into the body, which keeps this component free of
 * assumptions about what a record contains.
 */
@Component({
  selector: 'evm-data-card',
  standalone: true,
  templateUrl: './evm-data-card.component.html',
  styleUrl: './evm-data-card.component.scss',
  changeDetection: ChangeDetectionStrategy.OnPush
})
export class EvmDataCardComponent {
  /** The one value that identifies the record while the card is closed. */
  readonly title = input.required<string>();

  /** Optional second line, for context that does not deserve the whole title. */
  readonly subtitle = input<string>('');
}
