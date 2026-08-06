import { DecimalPipe } from '@angular/common';
import { Component, Input, OnInit, inject, signal } from '@angular/core';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { ConfirmationService, MessageService } from 'primeng/api';
import { ButtonModule } from 'primeng/button';
import { CardModule } from 'primeng/card';
import { DialogModule } from 'primeng/dialog';
import { InputNumberModule } from 'primeng/inputnumber';
import { InputTextModule } from 'primeng/inputtext';
import { TableModule } from 'primeng/table';
import { ToolbarModule } from 'primeng/toolbar';
import { TooltipModule } from 'primeng/tooltip';

import { ActivityService } from '../../../core/services/activity.service';
import { ProjectService } from '../../../core/services/project.service';
import { EvmIndexTagComponent } from '../../../shared/components/evm-index-tag.component';
import { ActivityEvm, ActivityRequest } from '../../../shared/models/activity.model';
import { ProjectEvm } from '../../../shared/models/project.model';
import { EvmComparisonChartComponent } from '../evm-comparison-chart/evm-comparison-chart.component';

const NAME_MAX_LENGTH = 150;
const MINIMUM_AMOUNT = 0;
const MINIMUM_PERCENTAGE = 0;
const MAXIMUM_PERCENTAGE = 100;
const TOAST_LIFETIME_MILLISECONDS = 4000;

@Component({
  selector: 'evm-project-detail',
  standalone: true,
  imports: [
    ReactiveFormsModule,
    RouterLink,
    DecimalPipe,
    TableModule,
    ButtonModule,
    CardModule,
    DialogModule,
    InputTextModule,
    InputNumberModule,
    ToolbarModule,
    TooltipModule,
    EvmIndexTagComponent,
    EvmComparisonChartComponent
  ],
  templateUrl: './project-detail.component.html'
})
export class ProjectDetailComponent implements OnInit {
  /** Bound from the route parameter by withComponentInputBinding. */
  @Input({ required: true, transform: (value: string) => Number(value) }) projectId!: number;

  private readonly projectService = inject(ProjectService);
  private readonly activityService = inject(ActivityService);
  private readonly confirmationService = inject(ConfirmationService);
  private readonly messageService = inject(MessageService);
  private readonly formBuilder = inject(FormBuilder);

  protected readonly project = signal<ProjectEvm | null>(null);
  protected readonly loading = signal(false);
  protected readonly dialogVisible = signal(false);
  protected readonly saving = signal(false);
  protected readonly editedActivityId = signal<number | null>(null);

  protected readonly nameMaxLength = NAME_MAX_LENGTH;
  protected readonly minimumAmount = MINIMUM_AMOUNT;
  protected readonly minimumPercentage = MINIMUM_PERCENTAGE;
  protected readonly maximumPercentage = MAXIMUM_PERCENTAGE;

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
    actualCost: [0, [Validators.required, Validators.min(MINIMUM_AMOUNT)]]
  });

  ngOnInit(): void {
    this.loadProject();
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
      actualCost: 0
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
      actualCost: activity.actualCost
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
      actualCost: formValue.actualCost ?? MINIMUM_AMOUNT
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
