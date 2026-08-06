import { Component } from '@angular/core';
import { RouterOutlet } from '@angular/router';
import { ToolbarModule } from 'primeng/toolbar';

@Component({
  selector: 'evm-root',
  standalone: true,
  imports: [RouterOutlet, ToolbarModule],
  template: `
    <p-toolbar>
      <ng-template pTemplate="start">
        <span class="text-xl font-bold">{{ applicationTitle }}</span>
      </ng-template>
    </p-toolbar>

    <main class="p-4">
      <router-outlet />
    </main>
  `
})
export class AppComponent {
  protected readonly applicationTitle = 'EVM Tracker';
}
