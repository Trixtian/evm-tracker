import { DecimalPipe } from '@angular/common';
import { Component, Input, OnInit, computed, inject, signal } from '@angular/core';
import { FormBuilder, FormsModule, ReactiveFormsModule, Validators } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { ConfirmationService, MenuItem, MessageService } from 'primeng/api';
import { BreadcrumbModule } from 'primeng/breadcrumb';
import { ButtonModule } from 'primeng/button';
import { CardModule } from 'primeng/card';
import { DialogModule } from 'primeng/dialog';
import { DropdownModule } from 'primeng/dropdown';
import { InputNumberModule } from 'primeng/inputnumber';
import { InputTextModule } from 'primeng/inputtext';
import { TableModule } from 'primeng/table';
import { ToolbarModule } from 'primeng/toolbar';
import { TooltipModule } from 'primeng/tooltip';

import { ActivityService } from '../../../core/services/activity.service';
import { ProjectService } from '../../../core/services/project.service';
import { UserService } from '../../../core/services/user.service';
import { EvmIndexTagComponent } from '../../../shared/components/evm-index-tag.component';
import { EvmDataCardComponent } from '../../../shared/components/evm-data-card/evm-data-card.component';
import { EvmMetricLabelComponent } from '../../../shared/components/evm-metric-label/evm-metric-label.component';
import {
  EvmSortButtonComponent,
  SortDirection
} from '../../../shared/components/evm-sort-button/evm-sort-button.component';
import { ActivityEvm, ActivityRequest } from '../../../shared/models/activity.model';
import { ProjectEvm } from '../../../shared/models/project.model';
import { AppUser } from '../../../shared/models/user.model';
import { EvmComparisonChartComponent } from '../evm-comparison-chart/evm-comparison-chart.component';

const NAME_MAX_LENGTH = 150;
const MINIMUM_AMOUNT = 0;
const MINIMUM_PERCENTAGE = 0;
const MAXIMUM_PERCENTAGE = 100;
const TOAST_LIFETIME_MILLISECONDS = 4000;
const ALL_ASSIGNEES = 'ALL';
const UNASSIGNED = 'UNASSIGNED';

/** Columns of the activity table that can be ordered, and how each one compares. */
export type ActivitySortColumn =
  | 'name'
  | 'assignedUsername'
  | 'budgetAtCompletion'
  | 'plannedProgressPercentage'
  | 'actualProgressPercentage'
  | 'plannedValue'
  | 'earnedValue'
  | 'actualCost'
  | 'costVariance'
  | 'scheduleVariance'
  | 'costPerformanceIndex'
  | 'schedulePerformanceIndex'
  | 'estimateAtCompletion';

const TEXT_COLUMNS: ReadonlySet<ActivitySortColumn> = new Set<ActivitySortColumn>([
  'name',
  'assignedUsername'
]);

interface AssigneeOption {
  readonly label: string;
  readonly value: string;
}

@Component({
  selector: 'evm-project-detail',
  standalone: true,
  imports: [
    // FormsModule backs the standalone [ngModel] dropdown used for the assignee filter.
    FormsModule,
    ReactiveFormsModule,
    RouterLink,
    DecimalPipe,
    BreadcrumbModule,
    TableModule,
    ButtonModule,
    CardModule,
    DialogModule,
    DropdownModule,
    InputTextModule,
    InputNumberModule,
    ToolbarModule,
    TooltipModule,
    EvmIndexTagComponent,
    EvmComparisonChartComponent,
    EvmSortButtonComponent,
    EvmDataCardComponent,
    EvmMetricLabelComponent
  ],
  templateUrl: './project-detail.component.html'
})
export class ProjectDetailComponent implements OnInit {
  /** Bound from the route parameter by withComponentInputBinding. */
  @Input({ required: true, transform: (value: string) => Number(value) }) projectId!: number;

  private readonly projectService = inject(ProjectService);
  private readonly activityService = inject(ActivityService);
  private readonly userService = inject(UserService);
  private readonly confirmationService = inject(ConfirmationService);
  private readonly messageService = inject(MessageService);
  private readonly formBuilder = inject(FormBuilder);

  protected readonly project = signal<ProjectEvm | null>(null);
  protected readonly assignableUsers = signal<AppUser[]>([]);
  protected readonly loading = signal(false);
  protected readonly dialogVisible = signal(false);
  protected readonly saving = signal(false);
  protected readonly editedActivityId = signal<number | null>(null);

  protected readonly nameMaxLength = NAME_MAX_LENGTH;
  protected readonly minimumAmount = MINIMUM_AMOUNT;
  protected readonly minimumPercentage = MINIMUM_PERCENTAGE;
  protected readonly maximumPercentage = MAXIMUM_PERCENTAGE;

  protected readonly breadcrumbHome: MenuItem = { icon: 'pi pi-home', routerLink: '/projects' };

  protected readonly breadcrumbItems = computed<MenuItem[]>(() => {
    const currentProject = this.project();
    const projectsEntry: MenuItem = { label: 'Proyectos', routerLink: '/projects' };
    return currentProject ? [projectsEntry, { label: currentProject.name }] : [projectsEntry];
  });

  protected assigneeFilter = ALL_ASSIGNEES;
  private readonly assigneeFilterSignal = signal(ALL_ASSIGNEES);

  protected readonly sortColumn = signal<ActivitySortColumn | null>(null);
  protected readonly sortDirection = signal<SortDirection>('asc');

  /** Built from the activities on screen, so it never offers a filter that yields nothing. */
  protected readonly assigneeOptions = computed<AssigneeOption[]>(() => {
    const activities = this.project()?.activities ?? [];
    const names = [
      ...new Set(
        activities
          .map((activity) => activity.assignedUsername)
          .filter((username): username is string => username !== null)
      )
    ].sort((left, right) => left.localeCompare(right, 'es', { sensitivity: 'base' }));

    const options: AssigneeOption[] = [{ label: 'Todos los responsables', value: ALL_ASSIGNEES }];
    if (activities.some((activity) => activity.assignedUsername === null)) {
      options.push({ label: 'Sin asignar', value: UNASSIGNED });
    }
    return options.concat(names.map((name) => ({ label: name, value: name })));
  });

  protected readonly hasActiveFilters = computed(() => this.assigneeFilterSignal() !== ALL_ASSIGNEES);

  protected readonly visibleActivities = computed(() =>
    this.sortActivities(this.filterActivities())
  );

  // Mirrors the server-side constraints of ActivityRequestDTO.
  protected readonly activityForm = this.formBuilder.nonNullable.group({
    name: ['', [Validators.required, Validators.maxLength(NAME_MAX_LENGTH)]],
    budgetAtCompletion: [0, [Validators.required, Validators.min(MINIMUM_AMOUNT)]],
    plannedProgressPercentage: [
      0,
      [Validators.required, Validators.min(MINIMUM_PERCENTAGE), Validators.max(MAXIMUM_PERCENTAGE)]
    ],
    actualProgressPercentage: [
      0,
      [Validators.required, Validators.min(MINIMUM_PERCENTAGE), Validators.max(MAXIMUM_PERCENTAGE)]
    ],
    actualCost: [0, [Validators.required, Validators.min(MINIMUM_AMOUNT)]],
    assignedUserId: this.formBuilder.control<number | null>(null)
  });

  ngOnInit(): void {
    this.loadProject();
    this.loadAssignableUsers();
  }

  protected onAssigneeFilterChange(value: string): void {
    this.assigneeFilter = value;
    this.assigneeFilterSignal.set(value);
  }

  protected clearFilters(): void {
    this.onAssigneeFilterChange(ALL_ASSIGNEES);
  }

  /** First click sorts text A→Z and numbers worst-first; clicking again inverts it. */
  protected toggleSort(column: ActivitySortColumn): void {
    if (this.sortColumn() === column) {
      this.sortDirection.update((direction) => (direction === 'asc' ? 'desc' : 'asc'));
      return;
    }
    this.sortColumn.set(column);
    this.sortDirection.set(TEXT_COLUMNS.has(column) ? 'asc' : 'desc');
  }

  protected isSortedBy(column: ActivitySortColumn): boolean {
    return this.sortColumn() === column;
  }

  private filterActivities(): ActivityEvm[] {
    const activities = this.project()?.activities ?? [];
    const assignee = this.assigneeFilterSignal();

    if (assignee === ALL_ASSIGNEES) {
      return [...activities];
    }
    if (assignee === UNASSIGNED) {
      return activities.filter((activity) => activity.assignedUsername === null);
    }
    return activities.filter((activity) => activity.assignedUsername === assignee);
  }

  private sortActivities(activities: ActivityEvm[]): ActivityEvm[] {
    const column = this.sortColumn();
    if (column === null) {
      return activities;
    }

    const factor = this.sortDirection() === 'asc' ? 1 : -1;
    // Already a copy from filterActivities, so sorting here cannot mutate the source.
    return activities.sort((left, right) => factor * compareActivities(left, right, column));
  }

  private loadAssignableUsers(): void {
    this.userService.findAssignable().subscribe({
      next: (users) => this.assignableUsers.set(users),
      // The picker degrades to "sin asignar" rather than blocking activity management.
      error: () => this.assignableUsers.set([])
    });
  }

  protected loadProject(): void {
    this.loading.set(true);
    this.projectService.findById(this.projectId).subscribe({
      next: (project) => {
        this.project.set(project);
        this.loading.set(false);
      },
      error: () => {
        this.project.set(null);
        this.loading.set(false);
      }
    });
  }

  protected openCreateDialog(): void {
    this.editedActivityId.set(null);
    this.activityForm.reset({
      name: '',
      budgetAtCompletion: 0,
      plannedProgressPercentage: 0,
      actualProgressPercentage: 0,
      actualCost: 0,
      assignedUserId: null
    });
    this.dialogVisible.set(true);
  }

  protected openEditDialog(activity: ActivityEvm): void {
    this.editedActivityId.set(activity.id);
    this.activityForm.reset({
      name: activity.name,
      budgetAtCompletion: activity.budgetAtCompletion,
      plannedProgressPercentage: activity.plannedProgressPercentage,
      actualProgressPercentage: activity.actualProgressPercentage,
      actualCost: activity.actualCost,
      assignedUserId: activity.assignedUserId
    });
    this.dialogVisible.set(true);
  }

  protected save(): void {
    if (this.activityForm.invalid) {
      this.activityForm.markAllAsTouched();
      return;
    }

    const formValue = this.activityForm.getRawValue();
    const request: ActivityRequest = {
      name: formValue.name.trim(),
      budgetAtCompletion: formValue.budgetAtCompletion ?? MINIMUM_AMOUNT,
      plannedProgressPercentage: formValue.plannedProgressPercentage ?? MINIMUM_PERCENTAGE,
      actualProgressPercentage: formValue.actualProgressPercentage ?? MINIMUM_PERCENTAGE,
      actualCost: formValue.actualCost ?? MINIMUM_AMOUNT,
      assignedUserId: formValue.assignedUserId
    };

    const activityId = this.editedActivityId();
    const operation = activityId === null
      ? this.activityService.create(this.projectId, request)
      : this.activityService.update(this.projectId, activityId, request);

    this.saving.set(true);
    operation.subscribe({
      next: () => {
        this.saving.set(false);
        this.dialogVisible.set(false);
        this.notifySuccess(activityId === null ? 'Actividad creada' : 'Actividad actualizada');
        // Reloading the project is what refreshes both the per-activity and the consolidated indicators.
        this.loadProject();
      },
      error: () => this.saving.set(false)
    });
  }

  protected confirmDelete(activity: ActivityEvm): void {
    this.confirmationService.confirm({
      header: 'Eliminar actividad',
      message: `Se eliminará "${activity.name}" y los indicadores del proyecto se recalcularán.`,
      icon: 'pi pi-exclamation-triangle',
      acceptLabel: 'Eliminar',
      rejectLabel: 'Cancelar',
      acceptButtonStyleClass: 'p-button-danger',
      accept: () => this.deleteActivity(activity.id)
    });
  }

  private deleteActivity(activityId: number): void {
    this.activityService.delete(this.projectId, activityId).subscribe(() => {
      this.notifySuccess('Actividad eliminada');
      this.loadProject();
    });
  }

  private notifySuccess(detail: string): void {
    this.messageService.add({
      severity: 'success',
      summary: 'Listo',
      detail,
      life: TOAST_LIFETIME_MILLISECONDS
    });
  }
}

function compareActivities(
  left: ActivityEvm,
  right: ActivityEvm,
  column: ActivitySortColumn
): number {
  if (TEXT_COLUMNS.has(column)) {
    // localeCompare with numeric so "Fase 10" lands after "Fase 9", not before it.
    return activityText(left, column).localeCompare(activityText(right, column), 'es', {
      sensitivity: 'base',
      numeric: true
    });
  }
  return activityNumber(left, column) - activityNumber(right, column);
}

function activityText(activity: ActivityEvm, column: ActivitySortColumn): string {
  return column === 'name' ? activity.name : (activity.assignedUsername ?? '');
}

/**
 * An undefined index or estimate sorts as -1, which parks it below every real value instead
 * of letting it masquerade as a zero in the middle of the ranking.
 */
function activityNumber(activity: ActivityEvm, column: ActivitySortColumn): number {
  const metrics = activity.metrics;
  switch (column) {
    case 'budgetAtCompletion':
      return activity.budgetAtCompletion;
    case 'plannedProgressPercentage':
      return activity.plannedProgressPercentage;
    case 'actualProgressPercentage':
      return activity.actualProgressPercentage;
    case 'plannedValue':
      return metrics.plannedValue;
    case 'earnedValue':
      return metrics.earnedValue;
    case 'actualCost':
      return metrics.actualCost;
    case 'costVariance':
      return metrics.costVariance;
    case 'scheduleVariance':
      return metrics.scheduleVariance;
    case 'costPerformanceIndex':
      return metrics.costPerformanceIndex ?? -1;
    case 'schedulePerformanceIndex':
      return metrics.schedulePerformanceIndex ?? -1;
    case 'estimateAtCompletion':
      return metrics.estimateAtCompletion ?? -1;
    default:
      return 0;
  }
}
