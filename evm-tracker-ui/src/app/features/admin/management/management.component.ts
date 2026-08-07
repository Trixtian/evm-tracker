import { Component, OnInit, computed, inject, signal } from '@angular/core';
import { FormBuilder, FormsModule, ReactiveFormsModule, Validators } from '@angular/forms';
import { MessageService } from 'primeng/api';
import { ButtonModule } from 'primeng/button';
import { DialogModule } from 'primeng/dialog';
import { DropdownModule } from 'primeng/dropdown';
import { InputTextModule } from 'primeng/inputtext';
import { PasswordModule } from 'primeng/password';
import { TableModule } from 'primeng/table';
import { TagModule } from 'primeng/tag';
import { TooltipModule } from 'primeng/tooltip';

import { AuthService } from '../../../core/services/auth.service';
import { UserService } from '../../../core/services/user.service';
import { EvmDataCardComponent } from '../../../shared/components/evm-data-card/evm-data-card.component';
import {
  EvmSortButtonComponent,
  SortDirection
} from '../../../shared/components/evm-sort-button/evm-sort-button.component';
import { AppUser, RoleName } from '../../../shared/models/user.model';
import { BogotaDatePipe } from '../../../shared/pipes/bogota-date.pipe';

const PASSWORD_MIN_LENGTH = 8;
const USERNAME_MAX_LENGTH = 60;
const FULL_NAME_MAX_LENGTH = 120;
const TOAST_LIFETIME_MILLISECONDS = 4000;
const ALL_ROLES = 'ALL';

export type UserSortColumn = 'username' | 'fullName' | 'role' | 'createdDate';

interface RoleOption {
  readonly label: string;
  readonly value: RoleName;
}

interface RoleFilterOption {
  readonly label: string;
  readonly value: RoleName | typeof ALL_ROLES;
}

/** ADMIN-only console for accounts and roles. */
@Component({
  selector: 'evm-management',
  standalone: true,
  imports: [
    // FormsModule backs the standalone [ngModel] controls used for filters and inline edits.
    FormsModule,
    ReactiveFormsModule,
    BogotaDatePipe,
    TableModule,
    ButtonModule,
    DialogModule,
    DropdownModule,
    InputTextModule,
    PasswordModule,
    TagModule,
    TooltipModule,
    EvmSortButtonComponent,
    EvmDataCardComponent
  ],
  templateUrl: './management.component.html'
})
export class ManagementComponent implements OnInit {
  private readonly userService = inject(UserService);
  private readonly authService = inject(AuthService);
  private readonly messageService = inject(MessageService);
  private readonly formBuilder = inject(FormBuilder);

  protected readonly users = signal<AppUser[]>([]);
  protected readonly loading = signal(false);
  protected readonly dialogVisible = signal(false);
  protected readonly saving = signal(false);
  /** Null while creating; holds the account being edited otherwise. */
  protected readonly editedUser = signal<AppUser | null>(null);

  protected searchFilter = '';
  protected roleFilter: RoleName | typeof ALL_ROLES = ALL_ROLES;
  private readonly searchFilterSignal = signal('');
  private readonly roleFilterSignal = signal<RoleName | typeof ALL_ROLES>(ALL_ROLES);

  protected readonly sortColumn = signal<UserSortColumn>('username');
  protected readonly sortDirection = signal<SortDirection>('asc');

  protected readonly passwordMinLength = PASSWORD_MIN_LENGTH;
  protected readonly currentUsername = computed(() => this.authService.session()?.username ?? '');

  // Not readonly: PrimeNG declares [options] as a mutable any[].
  protected readonly roleOptions: RoleOption[] = [
    { label: 'ADMIN · acceso total', value: 'ADMIN' },
    { label: 'GESTOR · solo sus proyectos', value: 'GESTOR' }
  ];

  protected readonly roleFilterOptions: RoleFilterOption[] = [
    { label: 'Todos los roles', value: ALL_ROLES },
    { label: 'ADMIN', value: 'ADMIN' },
    { label: 'GESTOR', value: 'GESTOR' }
  ];

  protected readonly isEditing = computed(() => this.editedUser() !== null);

  protected readonly dialogTitle = computed(() => {
    const user = this.editedUser();
    return user === null ? 'Nuevo usuario' : `Editar ${user.username}`;
  });

  protected readonly hasActiveFilters = computed(
    () => this.searchFilterSignal().length > 0 || this.roleFilterSignal() !== ALL_ROLES
  );

  protected readonly visibleUsers = computed(() => this.sortUsers(this.filterUsers()));

  /**
   * One form for both dialogs. The username is only used when creating: it identifies the
   * account in every audit entry, so editing it would break the trail.
   */
  protected readonly userForm = this.formBuilder.nonNullable.group({
    username: ['', [Validators.required, Validators.maxLength(USERNAME_MAX_LENGTH)]],
    fullName: ['', [Validators.maxLength(FULL_NAME_MAX_LENGTH)]],
    password: ['', [Validators.required, Validators.minLength(PASSWORD_MIN_LENGTH)]],
    role: ['GESTOR' as RoleName, [Validators.required]]
  });

  ngOnInit(): void {
    this.loadUsers();
  }

  protected loadUsers(): void {
    this.loading.set(true);
    this.userService.findAll().subscribe({
      next: (users) => {
        this.users.set(users);
        this.loading.set(false);
      },
      error: () => this.loading.set(false)
    });
  }

  protected onSearchFilterChange(value: string): void {
    this.searchFilter = value;
    this.searchFilterSignal.set(value.trim().toLowerCase());
  }

  protected onRoleFilterChange(value: RoleName | typeof ALL_ROLES): void {
    this.roleFilter = value;
    this.roleFilterSignal.set(value);
  }

  protected clearFilters(): void {
    this.onSearchFilterChange('');
    this.onRoleFilterChange(ALL_ROLES);
  }

  protected toggleSort(column: UserSortColumn): void {
    if (this.sortColumn() === column) {
      this.sortDirection.update((direction) => (direction === 'asc' ? 'desc' : 'asc'));
      return;
    }
    this.sortColumn.set(column);
    this.sortDirection.set(column === 'createdDate' ? 'desc' : 'asc');
  }

  protected isSortedBy(column: UserSortColumn): boolean {
    return this.sortColumn() === column;
  }

  protected openCreateDialog(): void {
    this.editedUser.set(null);
    this.userForm.reset({ username: '', fullName: '', password: '', role: 'GESTOR' });
    this.userForm.controls.username.enable();
    // A new account needs a password; an edit only sets one when the field is filled in.
    this.userForm.controls.password.setValidators([
      Validators.required,
      Validators.minLength(PASSWORD_MIN_LENGTH)
    ]);
    this.userForm.controls.password.updateValueAndValidity();
    this.dialogVisible.set(true);
  }

  protected openEditDialog(user: AppUser): void {
    this.editedUser.set(user);
    this.userForm.reset({
      username: user.username,
      fullName: user.fullName ?? '',
      password: '',
      role: user.role
    });
    this.userForm.controls.username.disable();
    this.userForm.controls.password.setValidators([Validators.minLength(PASSWORD_MIN_LENGTH)]);
    this.userForm.controls.password.updateValueAndValidity();
    this.dialogVisible.set(true);
  }

  protected save(): void {
    if (this.userForm.invalid) {
      this.userForm.markAllAsTouched();
      return;
    }

    const formValue = this.userForm.getRawValue();
    const user = this.editedUser();
    this.saving.set(true);

    const operation =
      user === null
        ? this.userService.create({
            username: formValue.username.trim(),
            password: formValue.password,
            fullName: formValue.fullName.trim() || null,
            role: formValue.role
          })
        : this.userService.update(user.id, {
            fullName: formValue.fullName.trim() || null,
            role: formValue.role,
            // An empty field means "keep the current password", not "set it to empty".
            password: formValue.password.trim() || null
          });

    operation.subscribe({
      next: () => {
        this.saving.set(false);
        this.dialogVisible.set(false);
        this.notifySuccess(user === null ? 'Usuario creado' : 'Usuario actualizado');
        this.loadUsers();
      },
      error: () => this.saving.set(false)
    });
  }

  protected changeRole(user: AppUser, role: RoleName): void {
    if (role === user.role) {
      return;
    }
    this.userService.assignRole(user.id, { role }).subscribe({
      next: () => {
        this.notifySuccess(`Rol de ${user.username} actualizado a ${role}`);
        this.loadUsers();
      },
      // Reloads so the dropdown snaps back to the role the server actually kept.
      error: () => this.loadUsers()
    });
  }

  private filterUsers(): AppUser[] {
    const search = this.searchFilterSignal();
    const role = this.roleFilterSignal();

    return this.users().filter((user) => {
      const haystack = `${user.username} ${user.fullName ?? ''}`.toLowerCase();
      const matchesSearch = search === '' || haystack.includes(search);
      const matchesRole = role === ALL_ROLES || user.role === role;
      return matchesSearch && matchesRole;
    });
  }

  private sortUsers(users: AppUser[]): AppUser[] {
    const column = this.sortColumn();
    const factor = this.sortDirection() === 'asc' ? 1 : -1;

    // Copied first: sorting the array behind the signal in place would mutate the source.
    return [...users].sort((left, right) => factor * compare(left, right, column));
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

function compare(left: AppUser, right: AppUser, column: UserSortColumn): number {
  if (column === 'createdDate') {
    // Lexicographic order on an ISO timestamp is chronological order, no parsing needed.
    return (left.createdDate ?? '').localeCompare(right.createdDate ?? '');
  }

  const leftText = textOf(left, column);
  const rightText = textOf(right, column);
  return leftText.localeCompare(rightText, 'es', { sensitivity: 'base', numeric: true });
}

function textOf(user: AppUser, column: UserSortColumn): string {
  switch (column) {
    case 'username':
      return user.username;
    case 'fullName':
      return user.fullName ?? '';
    case 'role':
      return user.role;
    default:
      return '';
  }
}
