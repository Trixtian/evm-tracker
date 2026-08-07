import { DatePipe } from '@angular/common';
import { Component, OnInit, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { ButtonModule } from 'primeng/button';
import { DropdownModule } from 'primeng/dropdown';
import { TableModule } from 'primeng/table';
import { TagModule } from 'primeng/tag';

import { AuditLogService } from '../../../core/services/audit-log.service';
import { AuditAction, AuditLogEntry } from '../../../shared/models/audit-log.model';

const DEFAULT_PAGE_SIZE = 100;

interface PageSizeOption {
  label: string;
  value: number;
}

/** ADMIN-only traceability view: who did what, to which record and when. */
@Component({
  selector: 'evm-audit-log',
  standalone: true,
  imports: [FormsModule, DatePipe, TableModule, DropdownModule, ButtonModule, TagModule],
  templateUrl: './audit-log.component.html'
})
export class AuditLogComponent implements OnInit {
  private readonly auditLogService = inject(AuditLogService);

  protected readonly entries = signal<AuditLogEntry[]>([]);
  protected readonly loading = signal(false);
  protected pageSize = DEFAULT_PAGE_SIZE;

  protected readonly pageSizeOptions: PageSizeOption[] = [
    { label: 'Últimos 25', value: 25 },
    { label: 'Últimos 100', value: 100 },
    { label: 'Últimos 500', value: 500 }
  ];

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
}
