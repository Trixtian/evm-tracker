import { HttpClient, HttpParams } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';

import { environment } from '../../../environments/environment';
import { AuditLogEntry } from '../../shared/models/audit-log.model';

@Injectable({ providedIn: 'root' })
export class AuditLogService {
  private readonly httpClient = inject(HttpClient);
  private readonly auditLogsUrl = `${environment.apiBaseUrl}/admin/audit-logs`;

  findRecent(size: number): Observable<AuditLogEntry[]> {
    return this.httpClient.get<AuditLogEntry[]>(this.auditLogsUrl, {
      params: new HttpParams().set('size', size)
    });
  }
}
