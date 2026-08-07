import { DecimalPipe } from '@angular/common';
import { ChangeDetectionStrategy, Component, OnInit, computed, inject, signal } from '@angular/core';
import { Router, RouterLink } from '@angular/router';

import { AuthService } from '../../core/services/auth.service';
import { ProjectService } from '../../core/services/project.service';
import {
  PROJECT_HEALTH_LABELS,
  PROJECT_HEALTH_PARAM,
  ProjectHealth,
  resolveProjectHealth
} from '../../shared/models/project-health';
import {
  BarChartSeries,
  EvmBarChartComponent
} from '../../shared/components/evm-bar-chart/evm-bar-chart.component';
import {
  DonutSegment,
  EvmDonutChartComponent
} from '../../shared/components/evm-donut-chart/evm-donut-chart.component';
import { EvmMetricLabelComponent } from '../../shared/components/evm-metric-label/evm-metric-label.component';
import { ProjectEvm } from '../../shared/models/project.model';

const PARITY = 1;
const ATTENTION_LIMIT = 5;
const CHART_PROJECT_LIMIT = 6;
const UNDEFINED_PLACEHOLDER = '—';

interface PortfolioSummary {
  readonly projectCount: number;
  readonly activityCount: number;
  readonly budgetAtCompletion: number;
  readonly plannedValue: number;
  readonly earnedValue: number;
  readonly actualCost: number;
  readonly costVariance: number;
  readonly scheduleVariance: number;
  readonly costPerformanceIndex: number | null;
  readonly schedulePerformanceIndex: number | null;
  readonly byHealth: Readonly<Record<ProjectHealth, number>>;
}

const HEALTH_CHART_COLORS: Readonly<Record<ProjectHealth, string>> = {
  healthy: '--chart-positive',
  'over-budget': '--chart-negative',
  'behind-schedule': '--chart-warning',
  'not-applicable': '--chart-neutral'
};

const HEALTH_ORDER: readonly ProjectHealth[] = [
  'healthy',
  'over-budget',
  'behind-schedule',
  'not-applicable'
];

/**
 * Portfolio overview. Reads the same role-filtered endpoint as the project list, so a GESTOR
 * sees totals for what they are allowed to see, with no second rule to keep in sync.
 */
@Component({
  selector: 'evm-dashboard',
  standalone: true,
  imports: [
    RouterLink,
    DecimalPipe,
    EvmMetricLabelComponent,
    EvmBarChartComponent,
    EvmDonutChartComponent
  ],
  templateUrl: './dashboard.component.html',
  styleUrl: './dashboard.component.scss',
  changeDetection: ChangeDetectionStrategy.OnPush
})
export class DashboardComponent implements OnInit {
  private readonly projectService = inject(ProjectService);
  private readonly authService = inject(AuthService);
  private readonly router = inject(Router);

  protected readonly projects = signal<ProjectEvm[]>([]);
  protected readonly loading = signal(false);

  protected readonly displayName = this.authService.displayName;
  protected readonly isAdmin = this.authService.isAdmin;

  protected readonly summary = computed<PortfolioSummary>(() => summarise(this.projects()));

  /** Largest projects first: a chart with twenty bars communicates nothing. */
  protected readonly chartProjects = computed(() =>
    [...this.projects()]
      .sort(
        (left, right) =>
          right.consolidatedMetrics.budgetAtCompletion - left.consolidatedMetrics.budgetAtCompletion
      )
      .slice(0, CHART_PROJECT_LIMIT)
  );

  protected readonly chartCategories = computed(() =>
    this.chartProjects().map((project) => project.name)
  );

  protected readonly chartSeries = computed<BarChartSeries[]>(() => {
    const visible = this.chartProjects();
    return [
      {
        label: 'PV · planificado',
        colorVariable: '--chart-pv',
        values: visible.map((project) => project.consolidatedMetrics.plannedValue)
      },
      {
        label: 'EV · ganado',
        colorVariable: '--chart-ev',
        values: visible.map((project) => project.consolidatedMetrics.earnedValue)
      },
      {
        label: 'AC · costo real',
        colorVariable: '--chart-ac',
        values: visible.map((project) => project.consolidatedMetrics.actualCost)
      }
    ];
  });

  protected readonly healthSegments = computed<DonutSegment[]>(() => {
    const counts = this.summary().byHealth;
    return HEALTH_ORDER.map((health) => ({
      id: health,
      label: PROJECT_HEALTH_LABELS[health],
      value: counts[health],
      colorVariable: HEALTH_CHART_COLORS[health]
    }));
  });

  protected readonly needsAttention = computed(() =>
    this.projects()
      .filter((project) => isUnderperforming(project))
      .sort((left, right) => score(left) - score(right))
      .slice(0, ATTENTION_LIMIT)
  );

  ngOnInit(): void {
    this.loadProjects();
  }

  protected loadProjects(): void {
    this.loading.set(true);
    this.projectService.findAll().subscribe({
      next: (projects) => {
        this.projects.set(projects);
        this.loading.set(false);
      },
      error: () => this.loading.set(false)
    });
  }

  /**
   * The chart emits the column index rather than an identifier, which keeps it reusable;
   * mapping that index back to a project is this component's job.
   */
  protected openProjectDetail(categoryIndex: number): void {
    const project = this.chartProjects()[categoryIndex];
    if (project) {
      void this.router.navigate(['/projects', project.id]);
    }
  }

  /**
   * Hands the selection to the project list through the URL rather than a shared service,
   * so the filtered view is a real address the user can bookmark, share or reload.
   */
  protected openProjectsFiltered(health: string): void {
    void this.router.navigate(['/projects'], { queryParams: { [PROJECT_HEALTH_PARAM]: health } });
  }

  /** An undefined index is shown as a dash, never as zero, which would read as failure. */
  protected formatIndex(index: number | null): string {
    return index === null ? UNDEFINED_PLACEHOLDER : index.toFixed(2);
  }

  protected indexTone(index: number | null): 'good' | 'bad' | 'neutral' {
    if (index === null) {
      return 'neutral';
    }
    return index >= PARITY ? 'good' : 'bad';
  }

  protected varianceTone(value: number): 'good' | 'bad' | 'neutral' {
    if (value === 0) {
      return 'neutral';
    }
    return value > 0 ? 'good' : 'bad';
  }
}

function summarise(projects: readonly ProjectEvm[]): PortfolioSummary {
  const totals = projects.reduce(
    (accumulator, project) => {
      const metrics = project.consolidatedMetrics;
      accumulator.activityCount += project.activities.length;
      accumulator.budgetAtCompletion += metrics.budgetAtCompletion;
      accumulator.plannedValue += metrics.plannedValue;
      accumulator.earnedValue += metrics.earnedValue;
      accumulator.actualCost += metrics.actualCost;
      return accumulator;
    },
    { activityCount: 0, budgetAtCompletion: 0, plannedValue: 0, earnedValue: 0, actualCost: 0 }
  );

  // Counted with the shared classifier so the donut and the filtered list always agree.
  const byHealth: Record<ProjectHealth, number> = {
    healthy: 0,
    'over-budget': 0,
    'behind-schedule': 0,
    'not-applicable': 0
  };
  for (const project of projects) {
    byHealth[resolveProjectHealth(project.consolidatedMetrics)] += 1;
  }

  return {
    projectCount: projects.length,
    ...totals,
    costVariance: totals.earnedValue - totals.actualCost,
    scheduleVariance: totals.earnedValue - totals.plannedValue,
    // Same rule as the backend: 0/0 is neutral, a positive numerator over zero is undefined.
    costPerformanceIndex: safeRatio(totals.earnedValue, totals.actualCost),
    schedulePerformanceIndex: safeRatio(totals.earnedValue, totals.plannedValue),
    byHealth
  };
}

function safeRatio(numerator: number, divisor: number): number | null {
  if (divisor === 0) {
    return numerator === 0 ? PARITY : null;
  }
  return numerator / divisor;
}

function isBelowParity(index: number | null): boolean {
  return index !== null && index < PARITY;
}

function isUnderperforming(project: ProjectEvm): boolean {
  const metrics = project.consolidatedMetrics;
  return (
    isBelowParity(metrics.costPerformanceIndex) || isBelowParity(metrics.schedulePerformanceIndex)
  );
}

/** Lower is worse; an undefined index counts as parity so it never tops the list. */
function score(project: ProjectEvm): number {
  const metrics = project.consolidatedMetrics;
  return (metrics.costPerformanceIndex ?? PARITY) + (metrics.schedulePerformanceIndex ?? PARITY);
}
