import { Routes } from '@angular/router';

export const APP_ROUTES: Routes = [
  { path: '', pathMatch: 'full', redirectTo: 'projects' },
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
  { path: '**', redirectTo: 'projects' }
];
