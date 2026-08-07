import { Component, OnInit, computed, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { ButtonModule } from 'primeng/button';
import { DropdownModule } from 'primeng/dropdown';
import { InputTextModule } from 'primeng/inputtext';
import { TableModule } from 'primeng/table';
import { TagModule } from 'primeng/tag';

import { AuditLogService } from '../../../core/services/audit-log.service';
import { EvmDataCardComponent } from '../../../shared/components/evm-data-card/evm-data-card.component';
import {
  EvmSortButtonComponent,
  SortDirection
} from '../../../shared/components/evm-sort-button/evm-sort-button.component';
import {
  AuditAction,
  AuditLogEntry,
  auditActionLabel,
  auditEntityLabel
} from '../../../shared/models/audit-log.model';
import { BogotaDatePipe } from '../../../shared/pipes/bogota-date.pipe';

const DEFAULT_PAGE_SIZE = 100;
const ALL_ACTIONS = 'ALL';

export type AuditSortColumn = 'occurredAt' | 'username' | 'action' | 'entityType';

interface PageSizeOption {
  readonly label: string;
  readonly value: number;
}

interface ActionOption {
  readonly label: string;
  readonly value: AuditAction | typeof ALL_ACTIONS;
}

/** ADMIN-only traceability view: who did what, to which record and when. */
@Component({
  selector: 'evm-audit-log',
  standalone: true,
  imports: [
    FormsModule,
    BogotaDatePipe,
    TableModule,
    DropdownModule,
    InputTextModule,
    ButtonModule,
    TagModule,
    EvmSortButtonComponent,
    EvmDataCardComponent
  ],
  templateUrl: './audit-log.component.html'
})
export class AuditLogComponent implements OnInit {
  private readonly auditLogService = inject(AuditLogService);

  protected readonly entries = signal<AuditLogEntry[]>([]);
  protected readonly loading = signal(false);
  protected pageSize = DEFAULT_PAGE_SIZE;

  protected userFilter = '';
  protected actionFilter: AuditAction | typeof ALL_ACTIONS = ALL_ACTIONS;
  private readonly userFilterSignal = signal('');
  private readonly actionFilterSignal = signal<AuditAction | typeof ALL_ACTIONS>(ALL_ACTIONS);

  protected readonly sortColumn = signal<AuditSortColumn>('occurredAt');
  protected readonly sortDirection = signal<SortDirection>('desc');

  // Not readonly: PrimeNG declares [options] as a mutable any[].
  protected readonly pageSizeOptions: PageSizeOption[] = [
    { label: 'Últimos 25', value: 25 },
    { label: 'Últimos 100', value: 100 },
    { label: 'Últimos 500', value: 500 }
  ];

  protected readonly actionOptions: ActionOption[] = [
    { label: 'Todas las acciones', value: ALL_ACTIONS },
    { label: auditActionLabel('CREATE'), value: 'CREATE' },
    { label: auditActionLabel('UPDATE'), value: 'UPDATE' },
    { label: auditActionLabel('DELETE'), value: 'DELETE' },
    { label: auditActionLabel('LOGIN'), value: 'LOGIN' }
  ];

  protected readonly hasActiveFilters = computed(
    () => this.userFilterSignal().length > 0 || this.actionFilterSignal() !== ALL_ACTIONS
  );

  protected readonly visibleEntries = computed(() => this.sortEntries(this.filterEntries()));

  ngOnInit(): void {
    this.loadEntries();
  }

  protected loadEntries(): void {
    this.loading.set(true);
    this.auditLogService.findRecent(this.pageSize).subscribe({
      next: (entries) => {
        this.entries.set(entries);
        this.loading.set(false);
      },
      error: () => this.loading.set(false)
    });
  }

  protected onUserFilterChange(value: string): void {
    this.userFilter = value;
    this.userFilterSignal.set(value.trim().toLowerCase());
  }

  protected onActionFilterChange(value: AuditAction | typeof ALL_ACTIONS): void {
    this.actionFilter = value;
    this.actionFilterSignal.set(value);
  }

  protected clearFilters(): void {
    this.onUserFilterChange('');
    this.onActionFilterChange(ALL_ACTIONS);
  }

  /** First click sorts newest or A→Z; clicking the same column again inverts it. */
  protected toggleSort(column: AuditSortColumn): void {
    if (this.sortColumn() === column) {
      this.sortDirection.update((direction) => (direction === 'asc' ? 'desc' : 'asc'));
      return;
    }
    this.sortColumn.set(column);
    // A date is most useful newest-first; text reads better A→Z.
    this.sortDirection.set(column === 'occurredAt' ? 'desc' : 'asc');
  }

  protected isSortedBy(column: AuditSortColumn): boolean {
    return this.sortColumn() === column;
  }

  protected actionLabel(action: AuditAction): string {
    return auditActionLabel(action);
  }

  protected entityLabel(entityType: string): string {
    return auditEntityLabel(entityType);
  }

  protected severityOf(action: AuditAction): 'success' | 'info' | 'warning' | 'danger' {
    switch (action) {
      case 'CREATE':
        return 'success';
      case 'UPDATE':
        return 'warning';
      case 'DELETE':
        return 'danger';
      default:
        return 'info';
    }
  }

  private filterEntries(): AuditLogEntry[] {
    const username = this.userFilterSignal();
    const action = this.actionFilterSignal();

    return this.entries().filter((entry) => {
      const matchesUser = username === '' || entry.username.toLowerCase().includes(username);
      const matchesAction = action === ALL_ACTIONS || entry.action === action;
      return matchesUser && matchesAction;
    });
  }

  private sortEntries(entries: AuditLogEntry[]): AuditLogEntry[] {
    const column = this.sortColumn();
    const factor = this.sortDirection() === 'asc' ? 1 : -1;

    // Copied first: sorting the array behind the signal in place would mutate the source.
    return [...entries].sort((left, right) => factor * this.compare(left, right, column));
  }

  private compare(left: AuditLogEntry, right: AuditLogEntry, column: AuditSortColumn): number {
    if (column === 'occurredAt') {
      // Lexicographic order on an ISO timestamp is chronological order, no parsing needed.
      return left.occurredAt.localeCompare(right.occurredAt);
    }

    // Sorted by the Spanish label, which is what the user actually sees in the column.
    const leftText =
      column === 'username'
        ? left.username
        : column === 'action'
          ? auditActionLabel(left.action)
          : auditEntityLabel(left.entityType);
    const rightText =
      column === 'username'
        ? right.username
        : column === 'action'
          ? auditActionLabel(right.action)
          : auditEntityLabel(right.entityType);

    return leftText.localeCompare(rightText, 'es', { sensitivity: 'base', numeric: true });
  }
}
