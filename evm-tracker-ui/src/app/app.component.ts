import { Component, inject } from '@angular/core';
import { RouterLink, RouterOutlet } from '@angular/router';
import { PrimeNGConfig } from 'primeng/api';
import { ConfirmDialogModule } from 'primeng/confirmdialog';
import { ToastModule } from 'primeng/toast';
import { ToolbarModule } from 'primeng/toolbar';

@Component({
  selector: 'evm-root',
  standalone: true,
  imports: [RouterOutlet, RouterLink, ToolbarModule, ToastModule, ConfirmDialogModule],
  template: `
    <p-toolbar styleClass="border-noround border-x-none border-top-none">
      <ng-template pTemplate="start">
        <a routerLink="/projects" class="no-underline text-color flex align-items-center gap-2">
          <i class="pi pi-chart-bar text-primary text-2xl"></i>
          <span class="text-xl font-bold">{{ applicationTitle }}</span>
        </a>
      </ng-template>
      <ng-template pTemplate="end">
        <span class="text-sm text-color-secondary">{{ applicationSubtitle }}</span>
      </ng-template>
    </p-toolbar>

    <main class="p-3 md:p-4">
      <router-outlet />
    </main>

    <p-toast position="top-right" />
    <p-confirmDialog />
  `
})
export class AppComponent {
  protected readonly applicationTitle = 'EVM Tracker';
  protected readonly applicationSubtitle = 'Gestión del Valor Ganado';

  constructor() {
    inject(PrimeNGConfig).ripple = true;
  }
}
