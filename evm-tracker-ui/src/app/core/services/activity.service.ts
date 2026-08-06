import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';

import { environment } from '../../../environments/environment';
import { Activity, ActivityEvm, ActivityRequest } from '../../shared/models/activity.model';

@Injectable({ providedIn: 'root' })
export class ActivityService {
  private readonly httpClient = inject(HttpClient);

  findAllByProject(projectId: number): Observable<ActivityEvm[]> {
    return this.httpClient.get<ActivityEvm[]>(this.activitiesUrl(projectId));
  }

  create(projectId: number, request: ActivityRequest): Observable<Activity> {
    return this.httpClient.post<Activity>(this.activitiesUrl(projectId), request);
  }

  update(projectId: number, activityId: number, request: ActivityRequest): Observable<Activity> {
    return this.httpClient.put<Activity>(`${this.activitiesUrl(projectId)}/${activityId}`, request);
  }

  delete(projectId: number, activityId: number): Observable<void> {
    return this.httpClient.delete<void>(`${this.activitiesUrl(projectId)}/${activityId}`);
  }

  /** Activities are always addressed through their owning project. */
  private activitiesUrl(projectId: number): string {
    return `${environment.apiBaseUrl}/projects/${projectId}/activities`;
  }
}
