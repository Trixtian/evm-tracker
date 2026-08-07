import { NgTemplateOutlet } from '@angular/common';
import { Component, computed, inject, signal } from '@angular/core';
import { Router, RouterLink, RouterOutlet } from '@angular/router';
import { MenuItem } from 'primeng/api';
import { ButtonModule } from 'primeng/button';
import { PanelMenuModule } from 'primeng/panelmenu';
import { SidebarModule } from 'primeng/sidebar';
import { TagModule } from 'primeng/tag';
import { TooltipModule } from 'primeng/tooltip';

import { AuthService } from '../core/services/auth.service';

/**
 * Shell for every authenticated screen: fixed sidebar on desktop, off-canvas on mobile.
 * The menu is rebuilt from the role in the session, so a GESTOR never sees the admin group.
 */
@Component({
  selector: 'evm-main-layout',
  standalone: true,
  imports: [
    NgTemplateOutlet,
    RouterOutlet,
    RouterLink,
    PanelMenuModule,
    SidebarModule,
    ButtonModule,
    TagModule,
    TooltipModule
  ],
  templateUrl: './main-layout.component.html'
})
export class MainLayoutComponent {
  private readonly authService = inject(AuthService);
  private readonly router = inject(Router);

  protected readonly mobileSidebarVisible = signal(false);

  protected readonly displayName = this.authService.displayName;
  protected readonly role = this.authService.role;

  protected readonly menuItems = computed<MenuItem[]>(() => {
    const generalGroup: MenuItem = {
      label: 'General',
      expanded: true,
      items: [
        { label: 'Dashboard', icon: 'pi pi-home', routerLink: '/dashboard' },
        { label: 'Proyectos', icon: 'pi pi-folder', routerLink: '/projects' }
      ]
    };

    if (!this.authService.isAdmin()) {
      return [generalGroup];
    }

    return [
      generalGroup,
      {
        label: 'Administración',
        expanded: true,
        items: [
          { label: 'Usuarios y proyectos', icon: 'pi pi-users', routerLink: '/admin/management' },
          { label: 'Trazabilidad', icon: 'pi pi-history', routerLink: '/admin/logs' }
        ]
      }
    ];
  });

  protected closeMobileSidebar(): void {
    this.mobileSidebarVisible.set(false);
  }

  protected logout(): void {
    this.closeMobileSidebar();
    this.authService.logout(false);
    void this.router.navigate(['/login']);
  }
}
