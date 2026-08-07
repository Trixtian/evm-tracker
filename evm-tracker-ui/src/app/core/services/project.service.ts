import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';

import { environment } from '../../../environments/environment';
import { Project, ProjectEvm, ProjectRequest } from '../../shared/models/project.model';

@Injectable({ providedIn: 'root' })
export class ProjectService {
  private readonly httpClient = inject(HttpClient);
  private readonly projectsUrl = `${environment.apiBaseUrl}/projects`;

  /** Read endpoints return the EVM-enriched shape; write endpoints return the plain one. */
  findAll(): Observable<ProjectEvm[]> {
    return this.httpClient.get<ProjectEvm[]>(this.projectsUrl);
  }

  findById(projectId: number): Observable<ProjectEvm> {
    return this.httpClient.get<ProjectEvm>(`${this.projectsUrl}/${projectId}`);
  }

  create(request: ProjectRequest): Observable<Project> {
    return this.httpClient.post<Project>(this.projectsUrl, request);
  }

  update(projectId: number, request: ProjectRequest): Observable<Project> {
    return this.httpClient.put<Project>(`${this.projectsUrl}/${projectId}`, request);
  }

  delete(projectId: number): Observable<void> {
    return this.httpClient.delete<void>(`${this.projectsUrl}/${projectId}`);
  }
}
