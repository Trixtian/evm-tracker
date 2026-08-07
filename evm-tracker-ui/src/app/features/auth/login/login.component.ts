import { HttpErrorResponse, HttpStatusCode } from '@angular/common/http';
import { Component, inject, signal } from '@angular/core';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { ActivatedRoute, Router } from '@angular/router';
import { ButtonModule } from 'primeng/button';
import { InputTextModule } from 'primeng/inputtext';
import { PasswordModule } from 'primeng/password';

import { AuthService } from '../../../core/services/auth.service';

const DEFAULT_REDIRECT = '/dashboard';
const REDIRECT_QUERY_PARAM = 'redirectTo';

/*
 * One message for a rejected login, whatever the real reason was. The backend already refuses
 * to say whether it was the username, the password or a disabled account; repeating that
 * discretion here keeps the interface from becoming the weak link.
 */
const INVALID_CREDENTIALS_MESSAGE =
  'Credenciales incorrectas. Por favor, verifica tu usuario y contraseña.';
const UNREACHABLE_MESSAGE =
  'No se pudo contactar con el servidor. Inténtalo de nuevo en unos segundos.';
const UNEXPECTED_MESSAGE = 'No se pudo iniciar sesión. Inténtalo de nuevo.';
const NETWORK_ERROR_STATUS = 0;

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
  protected readonly errorMessage = signal<string | null>(null);

  protected readonly loginForm = this.formBuilder.nonNullable.group({
    username: ['', [Validators.required]],
    password: ['', [Validators.required]]
  });

  protected submit(): void {
    // A stale error under a form the user is retrying reads as a second failure.
    this.errorMessage.set(null);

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
      error: (response: HttpErrorResponse) => {
        this.submitting.set(false);
        this.errorMessage.set(describeFailure(response));
      }
    });
  }
}

/** Maps the status code to wording a person can act on, never the server's own text. */
function describeFailure(response: HttpErrorResponse): string {
  if (response.status === NETWORK_ERROR_STATUS) {
    return UNREACHABLE_MESSAGE;
  }
  if (
    response.status === HttpStatusCode.Unauthorized ||
    response.status === HttpStatusCode.BadRequest
  ) {
    return INVALID_CREDENTIALS_MESSAGE;
  }
  return UNEXPECTED_MESSAGE;
}
