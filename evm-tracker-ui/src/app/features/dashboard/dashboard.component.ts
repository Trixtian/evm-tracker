import { DecimalPipe } from '@angular/common';
import { Component, OnInit, computed, inject, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import { ButtonModule } from 'primeng/button';
import { TableModule } from 'primeng/table';

import { AuthService } from '../../core/services/auth.service';
import { ProjectService } from '../../core/services/project.service';
import { EvmIndexTagComponent } from '../../shared/components/evm-index-tag.component';
import { ProjectEvm } from '../../shared/models/project.model';

const PARITY_THRESHOLD = 1;
const TOP_ATTENTION_COUNT = 5;

interface PortfolioSummary {
  projectCount: number;
  activityCount: number;
  budgetAtCompletion: number;
  plannedValue: number;
  earnedValue: number;
  actualCost: number;
  costPerformanceIndex: number | null;
  schedulePerformanceIndex: number | null;
  projectsOverBudget: number;
  projectsBehindSchedule: number;
}

/**
 * Portfolio overview. Reads the same role-filtered endpoint as the project list, so a GESTOR
 * sees totals for their own projects only, with no extra rule to keep in sync.
 */
@Component({
  selector: 'evm-dashboard',
  standalone: true,
  imports: [RouterLink, DecimalPipe, TableModule, ButtonModule, EvmIndexTagComponent],
  templateUrl: './dashboard.component.html'
})
export class DashboardComponent implements OnInit {
  private readonly projectService = inject(ProjectService);
  private readonly authService = inject(AuthService);

  protected readonly projects = signal<ProjectEvm[]>([]);
  protected readonly loading = signal(false);

  protected readonly displayName = this.authService.displayName;
  protected readonly isAdmin = this.authService.isAdmin;

  protected readonly summary = computed<PortfolioSummary>(() => summarise(this.projects()));

  /** The projects a lead should look at first: worst cost performance, then worst schedule. */
  protected readonly needsAttention = computed(() =>
    this.projects()
      .filter((project) => isUnderperforming(project))
      .sort((left, right) => score(left) - score(right))
      .slice(0, TOP_ATTENTION_COUNT)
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
}

function summarise(projects: ProjectEvm[]): PortfolioSummary {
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

  return {
    projectCount: projects.length,
    ...totals,
    // Same rule as the backend: 0/0 is neutral, a positive numerator over zero is undefined.
    costPerformanceIndex: safeRatio(totals.earnedValue, totals.actualCost),
    schedulePerformanceIndex: safeRatio(totals.earnedValue, totals.plannedValue),
    projectsOverBudget: projects.filter((project) => isBelowParity(project.consolidatedMetrics.costPerformanceIndex))
      .length,
    projectsBehindSchedule: projects.filter((project) =>
      isBelowParity(project.consolidatedMetrics.schedulePerformanceIndex)
    ).length
  };
}

function safeRatio(numerator: number, divisor: number): number | null {
  if (divisor === 0) {
    return numerator === 0 ? PARITY_THRESHOLD : null;
  }
  return numerator / divisor;
}

function isBelowParity(index: number | null): boolean {
  return index !== null && index < PARITY_THRESHOLD;
}

function isUnderperforming(project: ProjectEvm): boolean {
  const metrics = project.consolidatedMetrics;
  return isBelowParity(metrics.costPerformanceIndex) || isBelowParity(metrics.schedulePerformanceIndex);
}

/** Lower is worse; undefined indices are treated as parity so they never top the list. */
function score(project: ProjectEvm): number {
  const metrics = project.consolidatedMetrics;
  return (
    (metrics.costPerformanceIndex ?? PARITY_THRESHOLD) +
    (metrics.schedulePerformanceIndex ?? PARITY_THRESHOLD)
  );
}
