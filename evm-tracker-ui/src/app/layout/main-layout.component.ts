import { ChangeDetectionStrategy, Component, computed, inject, signal } from '@angular/core';
import { Router, RouterLink, RouterLinkActive, RouterOutlet } from '@angular/router';

import { AuthService } from '../core/services/auth.service';

export interface NavigationEntry {
  readonly label: string;
  readonly route: string;
  /** Inline SVG path data: no icon library, one path per entry. */
  readonly icon: string;
}

export interface NavigationGroup {
  readonly id: string;
  readonly label: string;
  readonly entries: readonly NavigationEntry[];
}

const COLLAPSED_STORAGE_KEY = 'evm-tracker.sidebar-collapsed';
const MOBILE_BREAKPOINT_PX = 900;

const ICON_DASHBOARD =
  'M4 12.5 12 5l8 7.5V19a1.5 1.5 0 0 1-1.5 1.5h-3.25v-5h-6.5v5H5.5A1.5 1.5 0 0 1 4 19z';
const ICON_PROJECTS = 'M4 7.5A1.5 1.5 0 0 1 5.5 6h3.4l1.6 2h8A1.5 1.5 0 0 1 20 9.5v8A1.5 1.5 0 0 1 18.5 19h-13A1.5 1.5 0 0 1 4 17.5z';
const ICON_USERS =
  'M9 11.5a3.25 3.25 0 1 0 0-6.5 3.25 3.25 0 0 0 0 6.5m7.5.5a2.75 2.75 0 1 0 0-5.5 2.75 2.75 0 0 0 0 5.5M3 19.5c0-3 2.7-5 6-5s6 2 6 5zm14.5 0h3.5c0-2.4-1.8-4-4-4-.6 0-1.2.1-1.7.3.8.9 1.4 2.1 1.6 3.7z';
const ICON_AUDIT =
  'M12 4a8 8 0 1 0 7.4 5H17.2A6 6 0 1 1 12 6v3l4-3.5L12 2zm-1 4.5h2v4.2l3.1 1.8-1 1.7L11 14z';

/**
 * Application shell. There is no top header on purpose: it repeated the product name and the
 * user identity, both of which already live in the sidebar. Removing it gives the content a
 * full viewport height, which matters most on a laptop.
 */
@Component({
  selector: 'evm-main-layout',
  standalone: true,
  imports: [RouterOutlet, RouterLink, RouterLinkActive],
  templateUrl: './main-layout.component.html',
  styleUrl: './main-layout.component.scss',
  changeDetection: ChangeDetectionStrategy.OnPush,
  host: {
    '(document:keydown.escape)': 'closeDrawer()'
  }
})
export class MainLayoutComponent {
  private readonly authService = inject(AuthService);
  private readonly router = inject(Router);

  /** Desktop rail state, remembered between visits. */
  protected readonly collapsed = signal(readStoredCollapsed());

  /** Off-canvas drawer state on narrow screens; independent from the rail. */
  protected readonly drawerOpen = signal(false);

  /** Groups the user chose to fold. Only ids that are folded are stored. */
  protected readonly foldedGroups = signal<ReadonlySet<string>>(new Set<string>());

  protected readonly displayName = this.authService.displayName;
  protected readonly role = this.authService.role;
  protected readonly isAdmin = this.authService.isAdmin;

  protected readonly initials = computed(() => {
    const name = this.displayName().trim();
    if (!name) {
      return '?';
    }
    const parts = name.split(/\s+/).filter(Boolean);
    const letters = parts.length > 1 ? `${parts[0][0]}${parts[1][0]}` : name.slice(0, 2);
    return letters.toUpperCase();
  });

  protected readonly groups = computed<NavigationGroup[]>(() => {
    const general: NavigationGroup = {
      id: 'general',
      label: 'General',
      entries: [
        { label: 'Dashboard', route: '/dashboard', icon: ICON_DASHBOARD },
        { label: 'Proyectos', route: '/projects', icon: ICON_PROJECTS }
      ]
    };

    if (!this.isAdmin()) {
      return [general];
    }

    return [
      general,
      {
        id: 'administration',
        label: 'Administración',
        entries: [
          { label: 'Usuarios', route: '/admin/management', icon: ICON_USERS },
          { label: 'Trazabilidad', route: '/admin/logs', icon: ICON_AUDIT }
        ]
      }
    ];
  });

  protected isFolded(groupId: string): boolean {
    return this.foldedGroups().has(groupId);
  }

  protected toggleGroup(groupId: string): void {
    this.foldedGroups.update((current) => {
      const next = new Set(current);
      if (!next.delete(groupId)) {
        next.add(groupId);
      }
      return next;
    });
  }

  protected toggleCollapsed(): void {
    this.collapsed.update((isCollapsed) => {
      const next = !isCollapsed;
      localStorage.setItem(COLLAPSED_STORAGE_KEY, String(next));
      return next;
    });
  }

  protected openDrawer(): void {
    this.drawerOpen.set(true);
  }

  protected closeDrawer(): void {
    this.drawerOpen.set(false);
  }

  /** Navigating on a phone must dismiss the drawer, or the new page stays hidden behind it. */
  protected onNavigate(): void {
    if (window.innerWidth < MOBILE_BREAKPOINT_PX) {
      this.closeDrawer();
    }
  }

  protected logout(): void {
    this.closeDrawer();
    this.authService.logout(false);
    void this.router.navigate(['/login']);
  }
}

/** A hand-edited or missing entry must never break bootstrapping. */
function readStoredCollapsed(): boolean {
  return localStorage.getItem(COLLAPSED_STORAGE_KEY) === 'true';
}
