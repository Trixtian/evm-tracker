import { Component, inject, signal } from '@angular/core';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { ActivatedRoute, Router } from '@angular/router';
import { ButtonModule } from 'primeng/button';
import { InputTextModule } from 'primeng/inputtext';
import { PasswordModule } from 'primeng/password';

import { AuthService } from '../../../core/services/auth.service';

const DEFAULT_REDIRECT = '/dashboard';
const REDIRECT_QUERY_PARAM = 'redirectTo';

@Component({
  selector: 'evm-login',
  standalone: true,
  imports: [ReactiveFormsModule, InputTextModule, PasswordModule, ButtonModule],
  templateUrl: './login.component.html'
})
export class LoginComponent {
  private readonly authService = inject(AuthService);
  private readonly formBuilder = inject(FormBuilder);
  private readonly router = inject(Router);
  private readonly activatedRoute = inject(ActivatedRoute);

  protected readonly submitting = signal(false);

  protected readonly loginForm = this.formBuilder.nonNullable.group({
    username: ['', [Validators.required]],
    password: ['', [Validators.required]]
  });

  protected submit(): void {
    if (this.loginForm.invalid) {
      this.loginForm.markAllAsTouched();
      return;
    }

    this.submitting.set(true);
    this.authService.login(this.loginForm.getRawValue()).subscribe({
      next: () => {
        this.submitting.set(false);
        // Returns the user to whatever they were trying to reach before the guard stepped in.
        const redirectTo =
          this.activatedRoute.snapshot.queryParamMap.get(REDIRECT_QUERY_PARAM) ?? DEFAULT_REDIRECT;
        void this.router.navigateByUrl(redirectTo);
      },
      // The interceptor already showed the reason; only the local state needs resetting.
      error: () => this.submitting.set(false)
    });
  }
}
