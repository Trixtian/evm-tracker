import { DecimalPipe } from '@angular/common';
import { ChangeDetectionStrategy, Component, computed, input, output } from '@angular/core';

export interface BarChartSeries {
  readonly label: string;
  /** A CSS custom property name, so the palette lives in the tokens and not here. */
  readonly colorVariable: string;
  readonly values: readonly number[];
}

interface RenderedBar {
  readonly key: string;
  readonly x: number;
  readonly y: number;
  readonly width: number;
  readonly height: number;
  readonly colorVariable: string;
  readonly label: string;
  readonly value: number;
}

interface RenderedCategory {
  readonly key: string;
  readonly index: number;
  readonly label: string;
  readonly slotStart: number;
  readonly slotWidth: number;
}

interface GridLine {
  readonly key: string;
  readonly y: number;
  readonly value: number;
}

const VIEWBOX_WIDTH = 720;
const VIEWBOX_HEIGHT = 300;
const PLOT_TOP = 16;
const PLOT_BOTTOM = 250;
const PLOT_LEFT = 8;
const PLOT_RIGHT = 712;
const GROUP_GAP_RATIO = 0.28;
const BAR_GAP = 3;
const GRID_LINES = 4;
const BAR_RADIUS = 3;

/**
 * Grouped bar chart drawn as inline SVG. No charting library: the shape is simple enough
 * that a dependency would cost more than it saves, and this way it inherits the tokens.
 *
 * Scaling happens through the viewBox, so it is fluid at any width without a resize listener.
 * When interactive, the whole column is the target, not the individual bars: a bar is a few
 * pixels wide and impossible to hit reliably on a phone.
 */
@Component({
  selector: 'evm-bar-chart',
  standalone: true,
  imports: [DecimalPipe],
  templateUrl: './evm-bar-chart.component.html',
  styleUrl: './evm-bar-chart.component.scss',
  changeDetection: ChangeDetectionStrategy.OnPush
})
export class EvmBarChartComponent {
  readonly categories = input.required<readonly string[]>();
  readonly series = input.required<readonly BarChartSeries[]>();
  readonly interactive = input(false);
  /** Describes what a click does, for the accessible name of each column. */
  readonly selectionHint = input('Abrir');

  /** Emits the index of the selected category, so the caller owns the mapping to an entity. */
  readonly categorySelected = output<number>();

  protected readonly viewBox = `0 0 ${VIEWBOX_WIDTH} ${VIEWBOX_HEIGHT}`;
  protected readonly plotTop = PLOT_TOP;
  protected readonly plotBottom = PLOT_BOTTOM;
  protected readonly plotLeft = PLOT_LEFT;
  protected readonly plotRight = PLOT_RIGHT;
  protected readonly plotHeight = PLOT_BOTTOM - PLOT_TOP;

  protected readonly isEmpty = computed(() => this.categories().length === 0);

  /** Rounded up so the tallest bar never touches the top edge. */
  private readonly scaleMaximum = computed(() => {
    const highest = Math.max(
      0,
      ...this.series().flatMap((entry) => entry.values.map((value) => value ?? 0))
    );
    return highest === 0 ? 1 : highest * 1.08;
  });

  protected readonly gridLines = computed<GridLine[]>(() => {
    const maximum = this.scaleMaximum();
    return Array.from({ length: GRID_LINES + 1 }, (_, index) => {
      const ratio = index / GRID_LINES;
      return {
        key: `grid-${index}`,
        y: PLOT_BOTTOM - ratio * (PLOT_BOTTOM - PLOT_TOP),
        value: ratio * maximum
      };
    });
  });

  protected readonly renderedCategories = computed<RenderedCategory[]>(() => {
    const slot = this.categorySlotWidth();
    return this.categories().map((label, index) => ({
      key: `category-${index}`,
      index,
      label,
      slotStart: PLOT_LEFT + slot * index,
      slotWidth: slot
    }));
  });

  protected readonly bars = computed<RenderedBar[]>(() => {
    const seriesList = this.series();
    const slot = this.categorySlotWidth();
    const groupWidth = slot * (1 - GROUP_GAP_RATIO);
    const barWidth = Math.max(
      2,
      (groupWidth - BAR_GAP * (seriesList.length - 1)) / Math.max(1, seriesList.length)
    );
    const maximum = this.scaleMaximum();
    const plotHeight = PLOT_BOTTOM - PLOT_TOP;

    return this.categories().flatMap((categoryLabel, categoryIndex) => {
      const groupStart = PLOT_LEFT + slot * categoryIndex + (slot - groupWidth) / 2;

      return seriesList.map((entry, seriesIndex) => {
        const value = entry.values[categoryIndex] ?? 0;
        const height = Math.max(1, (value / maximum) * plotHeight);
        return {
          key: `bar-${categoryIndex}-${seriesIndex}`,
          x: groupStart + seriesIndex * (barWidth + BAR_GAP),
          y: PLOT_BOTTOM - height,
          width: barWidth,
          height,
          colorVariable: entry.colorVariable,
          label: `${categoryLabel} · ${entry.label}`,
          value
        };
      });
    });
  });

  protected barRadius(bar: RenderedBar): number {
    return Math.min(BAR_RADIUS, bar.width / 2);
  }

  protected select(index: number): void {
    if (this.interactive()) {
      this.categorySelected.emit(index);
    }
  }

  private categorySlotWidth(): number {
    return (PLOT_RIGHT - PLOT_LEFT) / Math.max(1, this.categories().length);
  }
}
