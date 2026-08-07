import { DecimalPipe } from '@angular/common';
import { Component, OnInit, inject, signal } from '@angular/core';
import { FormBuilder, FormsModule, ReactiveFormsModule, Validators } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { MessageService } from 'primeng/api';
import { ButtonModule } from 'primeng/button';
import { DialogModule } from 'primeng/dialog';
import { DropdownModule } from 'primeng/dropdown';
import { InputTextModule } from 'primeng/inputtext';
import { PasswordModule } from 'primeng/password';
import { TableModule } from 'primeng/table';
import { TabViewModule } from 'primeng/tabview';
import { TagModule } from 'primeng/tag';

import { ProjectService } from '../../../core/services/project.service';
import { UserService } from '../../../core/services/user.service';
import { EvmIndexTagComponent } from '../../../shared/components/evm-index-tag.component';
import { ProjectEvm } from '../../../shared/models/project.model';
import { AppUser, RoleName } from '../../../shared/models/user.model';

const PASSWORD_MIN_LENGTH = 8;
const USERNAME_MAX_LENGTH = 60;
const TOAST_LIFETIME_MILLISECONDS = 4000;

interface RoleOption {
  label: string;
  value: RoleName;
}

/** ADMIN-only console: every project in the portfolio plus user and role administration. */
@Component({
  selector: 'evm-management',
  standalone: true,
  imports: [
    // FormsModule backs the standalone [ngModel] dropdown used for inline role changes.
    FormsModule,
    ReactiveFormsModule,
    RouterLink,
    DecimalPipe,
    TableModule,
    TabViewModule,
    ButtonModule,
    DialogModule,
    DropdownModule,
    InputTextModule,
    PasswordModule,
    TagModule,
    EvmIndexTagComponent
  ],
  templateUrl: './management.component.html'
})
export class ManagementComponent implements OnInit {
  private readonly userService = inject(UserService);
  private readonly projectService = inject(ProjectService);
  private readonly messageService = inject(MessageService);
  private readonly formBuilder = inject(FormBuilder);

  protected readonly users = signal<AppUser[]>([]);
  protected readonly projects = signal<ProjectEvm[]>([]);
  protected readonly loadingUsers = signal(false);
  protected readonly loadingProjects = signal(false);
  protected readonly dialogVisible = signal(false);
  protected readonly saving = signal(false);

  protected readonly passwordMinLength = PASSWORD_MIN_LENGTH;
  protected readonly roleOptions: RoleOption[] = [
    { label: 'ADMIN · acceso total', value: 'ADMIN' },
    { label: 'GESTOR · solo sus proyectos', value: 'GESTOR' }
  ];

  // Mirrors CreateUserRequestDTO, including the server-side password length rule.
  protected readonly userForm = this.formBuilder.nonNullable.group({
    username: ['', [Validators.required, Validators.maxLength(USERNAME_MAX_LENGTH)]],
    password: ['', [Validators.required, Validators.minLength(PASSWORD_MIN_LENGTH)]],
    fullName: [''],
    role: ['GESTOR' as RoleName, [Validators.required]]
  });

  ngOnInit(): void {
    this.loadUsers();
    this.loadProjects();
  }

  protected loadUsers(): void {
    this.loadingUsers.set(true);
    this.userService.findAll().subscribe({
      next: (users) => {
        this.users.set(users);
        this.loadingUsers.set(false);
      },
      error: () => this.loadingUsers.set(false)
    });
  }

  protected loadProjects(): void {
    this.loadingProjects.set(true);
    this.projectService.findAll().subscribe({
      next: (projects) => {
        this.projects.set(projects);
        this.loadingProjects.set(false);
      },
      error: () => this.loadingProjects.set(false)
    });
  }

  protected openCreateDialog(): void {
    this.userForm.reset({ username: '', password: '', fullName: '', role: 'GESTOR' });
    this.dialogVisible.set(true);
  }

  protected createUser(): void {
    if (this.userForm.invalid) {
      this.userForm.markAllAsTouched();
      return;
    }

    const formValue = this.userForm.getRawValue();
    this.saving.set(true);
    this.userService
      .create({
        username: formValue.username.trim(),
        password: formValue.password,
        fullName: formValue.fullName.trim() || null,
        role: formValue.role
      })
      .subscribe({
        next: () => {
          this.saving.set(false);
          this.dialogVisible.set(false);
          this.notifySuccess('Usuario creado');
          this.loadUsers();
        },
        error: () => this.saving.set(false)
      });
  }

  protected changeRole(user: AppUser, role: RoleName): void {
    if (role === user.role) {
      return;
    }
    this.userService.assignRole(user.id, { role }).subscribe(() => {
      this.notifySuccess(`Rol de ${user.username} actualizado a ${role}`);
      this.loadUsers();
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
