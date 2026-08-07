import { Routes } from '@angular/router';

import { authGuard, guestGuard } from './core/guards/auth.guard';
import { requireRole } from './core/guards/role.guard';

export const APP_ROUTES: Routes = [
  {
    path: 'login',
    title: 'Iniciar sesión | EVM Tracker',
    canActivate: [guestGuard],
    loadComponent: () =>
      import('./features/auth/login/login.component').then((module) => module.LoginComponent)
  },
  {
    // Everything below the shell requires a session; the guard runs once for the whole branch.
    path: '',
    canActivate: [authGuard],
    loadComponent: () =>
      import('./layout/main-layout.component').then((module) => module.MainLayoutComponent),
    children: [
      { path: '', pathMatch: 'full', redirectTo: 'dashboard' },
      {
        path: 'dashboard',
        title: 'Dashboard | EVM Tracker',
        loadComponent: () =>
          import('./features/dashboard/dashboard.component').then(
            (module) => module.DashboardComponent
          )
      },
      {
        path: 'projects',
        title: 'Proyectos | EVM Tracker',
        loadComponent: () =>
          import('./features/projects/project-list/project-list.component').then(
            (module) => module.ProjectListComponent
          )
      },
      {
        path: 'projects/:projectId',
        title: 'Detalle del proyecto | EVM Tracker',
        loadComponent: () =>
          import('./features/projects/project-detail/project-detail.component').then(
            (module) => module.ProjectDetailComponent
          )
      },
      {
        path: 'admin/management',
        title: 'Administración | EVM Tracker',
        canActivate: [requireRole('ADMIN')],
        loadComponent: () =>
          import('./features/admin/management/management.component').then(
            (module) => module.ManagementComponent
          )
      },
      {
        path: 'admin/logs',
        title: 'Trazabilidad | EVM Tracker',
        canActivate: [requireRole('ADMIN')],
        loadComponent: () =>
          import('./features/admin/audit-log/audit-log.component').then(
            (module) => module.AuditLogComponent
          )
      }
    ]
  },
  { path: '**', redirectTo: '' }
];
