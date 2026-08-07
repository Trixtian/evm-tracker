import { ChangeDetectionStrategy, Component, computed, input, output } from '@angular/core';

export interface DonutSegment {
  /** Stable key emitted on selection, so the caller routes on data and not on a label. */
  readonly id: string;
  readonly label: string;
  readonly value: number;
  /** A CSS custom property name, so the palette lives in the tokens and not here. */
  readonly colorVariable: string;
}

interface RenderedSegment {
  readonly id: string;
  readonly label: string;
  readonly value: number;
  readonly percentage: number;
  readonly colorVariable: string;
  readonly dashArray: string;
  readonly dashOffset: number;
}

const RADIUS = 60;
const CIRCUMFERENCE = 2 * Math.PI * RADIUS;
const FULL_TURN = 100;

/**
 * Donut built from stroke-dasharray on concentric circles. Every segment is a full circle
 * with a visible arc, which avoids arc-path trigonometry and stays crisp at any size.
 *
 * When interactive, the legend rows are the real controls: an arc is a fiddly target and a
 * button carries its own focus and keyboard behaviour for free. The arcs stay clickable too.
 */
@Component({
  selector: 'evm-donut-chart',
  standalone: true,
  templateUrl: './evm-donut-chart.component.html',
  styleUrl: './evm-donut-chart.component.scss',
  changeDetection: ChangeDetectionStrategy.OnPush
})
export class EvmDonutChartComponent {
  readonly segments = input.required<readonly DonutSegment[]>();
  readonly centreValue = input<string>('');
  readonly centreLabel = input<string>('');
  readonly interactive = input(false);
  /** Describes what a click does, for the accessible name of each row. */
  readonly selectionHint = input('Filtrar por');

  readonly segmentSelected = output<string>();

  protected readonly radius = RADIUS;

  protected readonly total = computed(() =>
    this.segments().reduce((sum, segment) => sum + Math.max(0, segment.value), 0)
  );

  protected readonly isEmpty = computed(() => this.total() === 0);

  protected readonly renderedSegments = computed<RenderedSegment[]>(() => {
    const total = this.total();
    if (total === 0) {
      return [];
    }

    let consumed = 0;
    return this.segments()
      .filter((segment) => segment.value > 0)
      .map((segment) => {
        const percentage = (segment.value / total) * FULL_TURN;
        const visible = (percentage / FULL_TURN) * CIRCUMFERENCE;
        // A negative offset rotates each arc to start where the previous one ended.
        const offset = -((consumed / FULL_TURN) * CIRCUMFERENCE);
        consumed += percentage;

        return {
          id: segment.id,
          label: segment.label,
          value: segment.value,
          percentage,
          colorVariable: segment.colorVariable,
          dashArray: `${visible} ${CIRCUMFERENCE - visible}`,
          dashOffset: offset
        };
      });
  });

  protected select(segmentId: string): void {
    if (this.interactive()) {
      this.segmentSelected.emit(segmentId);
    }
  }
}
