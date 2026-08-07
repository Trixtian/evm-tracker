import { DecimalPipe } from '@angular/common';
import { Component, OnInit, inject, signal } from '@angular/core';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { Router, RouterLink } from '@angular/router';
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
import { ProjectEvm, ProjectRequest } from '../../../shared/models/project.model';

const NAME_MAX_LENGTH = 150;
const DESCRIPTION_MAX_LENGTH = 1000;
const TOAST_LIFETIME_MILLISECONDS = 4000;

@Component({
  selector: 'evm-project-list',
  standalone: true,
  imports: [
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
    EvmIndexTagComponent
  ],
  templateUrl: './project-list.component.html'
})
export class ProjectListComponent implements OnInit {
  private readonly projectService = inject(ProjectService);
  private readonly confirmationService = inject(ConfirmationService);
  private readonly messageService = inject(MessageService);
  private readonly formBuilder = inject(FormBuilder);
  private readonly router = inject(Router);

  /** Only an ADMIN sees projects from other people, so only they need the owner column. */
  protected readonly isAdmin = inject(AuthService).isAdmin;

  protected readonly projects = signal<ProjectEvm[]>([]);
  protected readonly loading = signal(false);
  protected readonly dialogVisible = signal(false);
  protected readonly saving = signal(false);
  protected readonly editedProjectId = signal<number | null>(null);

  protected readonly nameMaxLength = NAME_MAX_LENGTH;
  protected readonly descriptionMaxLength = DESCRIPTION_MAX_LENGTH;

  // Mirrors the server-side constraints so the user is told before the request leaves.
  protected readonly projectForm = this.formBuilder.nonNullable.group({
    name: ['', [Validators.required, Validators.maxLength(NAME_MAX_LENGTH)]],
    description: ['', [Validators.maxLength(DESCRIPTION_MAX_LENGTH)]]
  });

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
    const operation = projectId === null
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
      acceptButtonStyleClass: 'p-button-danger',
      accept: () => this.deleteProject(project.id)
    });
  }

  protected openDetail(projectId: number): void {
    void this.router.navigate(['/projects', projectId]);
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
