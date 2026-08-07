import { Component, inject } from '@angular/core';
import { RouterOutlet } from '@angular/router';
import { PrimeNGConfig } from 'primeng/api';
import { ConfirmDialogModule } from 'primeng/confirmdialog';
import { ToastModule } from 'primeng/toast';

/**
 * Root shell. Deliberately thin: the chrome lives in MainLayoutComponent, so the login
 * screen can render full-page without a sidebar. Toast and confirm dialog stay here
 * because both routes need them.
 */
@Component({
  selector: 'evm-root',
  standalone: true,
  imports: [RouterOutlet, ToastModule, ConfirmDialogModule],
  template: `
    <router-outlet />
    <p-toast position="top-right" />
    <p-confirmDialog [style]="{ width: '28rem' }" />
  `
})
export class AppComponent {
  constructor() {
    inject(PrimeNGConfig).ripple = true;
  }
}
