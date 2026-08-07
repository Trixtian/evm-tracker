import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';

import { environment } from '../../../environments/environment';
import {
  AppUser,
  AssignRoleRequest,
  CreateUserRequest,
  UpdateUserRequest
} from '../../shared/models/user.model';

@Injectable({ providedIn: 'root' })
export class UserService {
  private readonly httpClient = inject(HttpClient);
  private readonly adminUsersUrl = `${environment.apiBaseUrl}/admin/users`;
  private readonly directoryUrl = `${environment.apiBaseUrl}/users`;

  /** Readable by any authenticated user; used to populate the activity assignment picker. */
  findAssignable(): Observable<AppUser[]> {
    return this.httpClient.get<AppUser[]>(this.directoryUrl);
  }

  findAll(): Observable<AppUser[]> {
    return this.httpClient.get<AppUser[]>(this.adminUsersUrl);
  }

  create(request: CreateUserRequest): Observable<AppUser> {
    return this.httpClient.post<AppUser>(this.adminUsersUrl, request);
  }

  /** Full edit: name, role and optionally the password. */
  update(userId: number, request: UpdateUserRequest): Observable<AppUser> {
    return this.httpClient.put<AppUser>(`${this.adminUsersUrl}/${userId}`, request);
  }

  /** Narrow endpoint behind the inline dropdown in the table. */
  assignRole(userId: number, request: AssignRoleRequest): Observable<AppUser> {
    return this.httpClient.put<AppUser>(`${this.adminUsersUrl}/${userId}/role`, request);
  }
}
