import { DecimalPipe } from '@angular/common';
import { Component, OnInit, computed, inject, signal } from '@angular/core';
import { FormBuilder, FormsModule, ReactiveFormsModule, Validators } from '@angular/forms';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { ConfirmationService, MessageService } from 'primeng/api';
import { ButtonModule } from 'primeng/button';
import { DialogModule } from 'primeng/dialog';
import { InputTextModule } from 'primeng/inputtext';
import { InputTextareaModule } from 'primeng/inputtextarea';
import { TableModule } from 'primeng/table';
import { TagModule } from 'primeng/tag';
import { ToolbarModule } from 'primeng/toolbar';
import { TooltipModule } from 'primeng/tooltip';

import { AuthService } from '../../../core/services/auth.service';
import { ProjectService } from '../../../core/services/project.service';
import { EvmIndexTagComponent } from '../../../shared/components/evm-index-tag.component';
import { EvmDataCardComponent } from '../../../shared/components/evm-data-card/evm-data-card.component';
import { EvmMetricLabelComponent } from '../../../shared/components/evm-metric-label/evm-metric-label.component';
import {
  EvmSortButtonComponent,
  SortDirection
} from '../../../shared/components/evm-sort-button/evm-sort-button.component';
import {
  PROJECT_HEALTH_LABELS,
  PROJECT_HEALTH_PARAM,
  ProjectHealth,
  isProjectHealth,
  resolveProjectHealth
} from '../../../shared/models/project-health';
import { ProjectEvm, ProjectRequest } from '../../../shared/models/project.model';

const NAME_MAX_LENGTH = 150;
const DESCRIPTION_MAX_LENGTH = 1000;
const TOAST_LIFETIME_MILLISECONDS = 4000;

/** Columns the table can be ordered by, with the kind of comparison each one needs. */
export type SortableColumn =
  | 'name'
  | 'owner'
  | 'activities'
  | 'budgetAtCompletion'
  | 'plannedValue'
  | 'earnedValue'
  | 'actualCost'
  | 'costPerformanceIndex'
  | 'schedulePerformanceIndex';

const TEXT_COLUMNS: ReadonlySet<SortableColumn> = new Set<SortableColumn>(['name', 'owner']);

@Component({
  selector: 'evm-project-list',
  standalone: true,
  imports: [
    FormsModule,
    ReactiveFormsModule,
    RouterLink,
    DecimalPipe,
    TableModule,
    ButtonModule,
    DialogModule,
    InputTextModule,
    InputTextareaModule,
    TagModule,
    ToolbarModule,
    TooltipModule,
    EvmIndexTagComponent,
    EvmSortButtonComponent,
    EvmDataCardComponent,
    EvmMetricLabelComponent
  ],
  templateUrl: './project-list.component.html'
})
export class ProjectListComponent implements OnInit {
  private readonly projectService = inject(ProjectService);
  private readonly confirmationService = inject(ConfirmationService);
  private readonly messageService = inject(MessageService);
  private readonly formBuilder = inject(FormBuilder);
  private readonly router = inject(Router);
  private readonly activatedRoute = inject(ActivatedRoute);

  /** Only an ADMIN sees projects from other people, so only they need the owner column. */
  protected readonly isAdmin = inject(AuthService).isAdmin;

  protected readonly projects = signal<ProjectEvm[]>([]);
  protected readonly loading = signal(false);
  protected readonly dialogVisible = signal(false);
  protected readonly saving = signal(false);
  protected readonly editedProjectId = signal<number | null>(null);

  protected nameFilter = '';
  protected ownerFilter = '';
  private readonly nameFilterSignal = signal('');
  private readonly ownerFilterSignal = signal('');

  /** Set when the user arrives from the portfolio chart on the dashboard. */
  protected readonly healthFilter = signal<ProjectHealth | null>(null);

  protected readonly sortColumn = signal<SortableColumn | null>(null);
  protected readonly sortDirection = signal<SortDirection>('asc');

  protected readonly nameMaxLength = NAME_MAX_LENGTH;
  protected readonly descriptionMaxLength = DESCRIPTION_MAX_LENGTH;
  protected readonly healthLabels = PROJECT_HEALTH_LABELS;

  protected readonly healthFilterLabel = computed(() => {
    const health = this.healthFilter();
    return health === null ? '' : PROJECT_HEALTH_LABELS[health];
  });

  protected readonly hasActiveFilters = computed(
    () =>
      this.nameFilterSignal().length > 0 ||
      this.ownerFilterSignal().length > 0 ||
      this.healthFilter() !== null
  );

  protected readonly visibleProjects = computed(() => this.sortProjects(this.filterProjects()));

  // Mirrors the server-side constraints so the user is told before the request leaves.
  protected readonly projectForm = this.formBuilder.nonNullable.group({
    name: ['', [Validators.required, Validators.maxLength(NAME_MAX_LENGTH)]],
    description: ['', [Validators.maxLength(DESCRIPTION_MAX_LENGTH)]]
  });

  ngOnInit(): void {
    const requestedHealth = this.activatedRoute.snapshot.queryParamMap.get(PROJECT_HEALTH_PARAM);
    if (isProjectHealth(requestedHealth)) {
      this.healthFilter.set(requestedHealth);
    }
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

  protected onNameFilterChange(value: string): void {
    this.nameFilter = value;
    this.nameFilterSignal.set(value.trim().toLowerCase());
  }

  protected onOwnerFilterChange(value: string): void {
    this.ownerFilter = value;
    this.ownerFilterSignal.set(value.trim().toLowerCase());
  }

  /** Also drops the query parameter, so a reload does not bring the filter back. */
  protected clearHealthFilter(): void {
    this.healthFilter.set(null);
    void this.router.navigate([], {
      relativeTo: this.activatedRoute,
      queryParams: {},
      replaceUrl: true
    });
  }

  protected clearAllFilters(): void {
    this.onNameFilterChange('');
    this.onOwnerFilterChange('');
    this.clearHealthFilter();
  }

  /** First click sorts ascending; clicking the same column again inverts it. */
  protected toggleSort(column: SortableColumn): void {
    if (this.sortColumn() === column) {
      this.sortDirection.update((direction) => (direction === 'asc' ? 'desc' : 'asc'));
      return;
    }
    this.sortColumn.set(column);
    // Text reads best A→Z; a number or an index is most useful worst-first.
    this.sortDirection.set(TEXT_COLUMNS.has(column) ? 'asc' : 'desc');
  }

  protected isSortedBy(column: SortableColumn): boolean {
    return this.sortColumn() === column;
  }

  protected openCreateDialog(): void {
    this.editedProjectId.set(null);
    this.projectForm.reset({ name: '', description: '' });
    this.dialogVisible.set(true);
  }

  protected openEditDialog(project: ProjectEvm): void {
    this.editedProjectId.set(project.id);
    this.projectForm.reset({ name: project.name, description: project.description ?? '' });
    this.dialogVisible.set(true);
  }

  protected save(): void {
    if (this.projectForm.invalid) {
      this.projectForm.markAllAsTouched();
      return;
    }

    const formValue = this.projectForm.getRawValue();
    const request: ProjectRequest = {
      name: formValue.name.trim(),
      // An empty textarea should clear the description, not store an empty string.
      description: formValue.description.trim() || null
    };

    const projectId = this.editedProjectId();
    const operation =
      projectId === null
        ? this.projectService.create(request)
        : this.projectService.update(projectId, request);

    this.saving.set(true);
    operation.subscribe({
      next: () => {
        this.saving.set(false);
        this.dialogVisible.set(false);
        this.notifySuccess(projectId === null ? 'Proyecto creado' : 'Proyecto actualizado');
        this.loadProjects();
      },
      error: () => this.saving.set(false)
    });
  }

  protected confirmDelete(project: ProjectEvm): void {
    this.confirmationService.confirm({
      header: 'Eliminar proyecto',
      message: `Se eliminará "${project.name}" y sus ${project.activities.length} actividad(es). Esta acción no se puede deshacer.`,
      icon: 'pi pi-exclamation-triangle',
      acceptLabel: 'Eliminar',
      rejectLabel: 'Cancelar',
      acceptButtonStyleClass: 'p-button-danger p-button-sm',
      rejectButtonStyleClass: 'p-button-text p-button-sm',
      accept: () => this.deleteProject(project.id)
    });
  }

  protected openDetail(projectId: number): void {
    void this.router.navigate(['/projects', projectId]);
  }

  private filterProjects(): ProjectEvm[] {
    const name = this.nameFilterSignal();
    const owner = this.ownerFilterSignal();
    const health = this.healthFilter();

    return this.projects().filter((project) => {
      const matchesName = name === '' || project.name.toLowerCase().includes(name);
      const matchesOwner =
        owner === '' || (project.ownerUsername ?? '').toLowerCase().includes(owner);
      const matchesHealth =
        health === null || resolveProjectHealth(project.consolidatedMetrics) === health;
      return matchesName && matchesOwner && matchesHealth;
    });
  }

  private sortProjects(projects: ProjectEvm[]): ProjectEvm[] {
    const column = this.sortColumn();
    if (column === null) {
      return projects;
    }

    const factor = this.sortDirection() === 'asc' ? 1 : -1;
    // Copied first: sorting the array behind the signal in place would mutate the source.
    return [...projects].sort((left, right) => factor * compare(left, right, column));
  }

  private deleteProject(projectId: number): void {
    this.projectService.delete(projectId).subscribe(() => {
      this.notifySuccess('Proyecto eliminado');
      this.loadProjects();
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

function compare(left: ProjectEvm, right: ProjectEvm, column: SortableColumn): number {
  if (TEXT_COLUMNS.has(column)) {
    // localeCompare with numeric so "Proyecto 10" lands after "Proyecto 9", not before it.
    return textOf(left, column).localeCompare(textOf(right, column), 'es', {
      sensitivity: 'base',
      numeric: true
    });
  }
  return numberOf(left, column) - numberOf(right, column);
}

function textOf(project: ProjectEvm, column: SortableColumn): string {
  return column === 'name' ? project.name : (project.ownerUsername ?? '');
}

/**
 * An undefined index sorts as if it were -1, which parks it below every real value instead
 * of letting it masquerade as a zero in the middle of the ranking.
 */
function numberOf(project: ProjectEvm, column: SortableColumn): number {
  const metrics = project.consolidatedMetrics;
  switch (column) {
    case 'activities':
      return project.activities.length;
    case 'budgetAtCompletion':
      return metrics.budgetAtCompletion;
    case 'plannedValue':
      return metrics.plannedValue;
    case 'earnedValue':
      return metrics.earnedValue;
    case 'actualCost':
      return metrics.actualCost;
    case 'costPerformanceIndex':
      return metrics.costPerformanceIndex ?? -1;
    case 'schedulePerformanceIndex':
      return metrics.schedulePerformanceIndex ?? -1;
    default:
      return 0;
  }
}
