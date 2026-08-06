import { Component, Input } from '@angular/core';
import { ChartModule } from 'primeng/chart';

import { ActivityEvm } from '../../../shared/models/activity.model';

interface ComparisonChartDataset {
  label: string;
  backgroundColor: string;
  borderRadius: number;
  data: number[];
}

interface ComparisonChartData {
  labels: string[];
  datasets: ComparisonChartDataset[];
}

const PLANNED_VALUE_COLOR = '#64748b';
const EARNED_VALUE_COLOR = '#22c55e';
const ACTUAL_COST_COLOR = '#f97316';
const BAR_RADIUS = 4;

/** Side-by-side reading of PV, EV and AC: the three curves an EVM review always compares. */
@Component({
  selector: 'evm-comparison-chart',
  standalone: true,
  imports: [ChartModule],
  template: `<p-chart type="bar" [data]="chartData" [options]="chartOptions" [style]="{ height: '22rem' }" />`
})
export class EvmComparisonChartComponent {
  @Input({ required: true }) set activities(activities: ActivityEvm[]) {
    this.chartData = {
      labels: activities.map((activity) => activity.name),
      datasets: [
        {
          label: 'PV (valor planificado)',
          backgroundColor: PLANNED_VALUE_COLOR,
          borderRadius: BAR_RADIUS,
          data: activities.map((activity) => activity.metrics.plannedValue)
        },
        {
          label: 'EV (valor ganado)',
          backgroundColor: EARNED_VALUE_COLOR,
          borderRadius: BAR_RADIUS,
          data: activities.map((activity) => activity.metrics.earnedValue)
        },
        {
          label: 'AC (costo real)',
          backgroundColor: ACTUAL_COST_COLOR,
          borderRadius: BAR_RADIUS,
          data: activities.map((activity) => activity.metrics.actualCost)
        }
      ]
    };
  }

  protected chartData: ComparisonChartData = { labels: [], datasets: [] };

  protected readonly chartOptions = {
    maintainAspectRatio: false,
    responsive: true,
    plugins: {
      legend: { position: 'bottom' }
    },
    scales: {
      x: { grid: { display: false } },
      y: { beginAtZero: true }
    }
  };
}
