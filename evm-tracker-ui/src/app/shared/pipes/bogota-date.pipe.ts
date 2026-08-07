import { formatDate } from '@angular/common';
import { Pipe, PipeTransform } from '@angular/core';

/** Colombia sits at UTC-5 all year: there is no daylight saving to track. */
const BOGOTA_OFFSET = '-0500';
const BOGOTA_ISO_SUFFIX = '-05:00';
const DEFAULT_FORMAT = 'dd/MM/yyyy HH:mm';
const LOCALE = 'es';
const EMPTY_PLACEHOLDER = '—';

/** Matches a trailing Z or ±hh:mm, which is how an instant announces its zone. */
const HAS_ZONE = /(?:Z|[+-]\d{2}:?\d{2})$/;

/**
 * Renders a backend timestamp in Bogotá time, whatever the browser's own timezone is.
 *
 * The API serialises LocalDateTime, so the string arrives with no offset. A bare ISO
 * date-time is interpreted by the browser as *its own* local time, which means the same
 * record reads differently in Bogotá and in Madrid. Attaching the offset before parsing
 * removes that ambiguity: the value is pinned to Colombia and then formatted there.
 *
 * This depends on the backend producing Bogotá wall-clock time, which docker-compose
 * guarantees by running the application container with TZ=America/Bogota.
 */
@Pipe({
  name: 'bogotaDate',
  standalone: true
})
export class BogotaDatePipe implements PipeTransform {
  transform(value: string | Date | null | undefined, format: string = DEFAULT_FORMAT): string {
    if (value === null || value === undefined || value === '') {
      return EMPTY_PLACEHOLDER;
    }

    try {
      return formatDate(this.pinToBogota(value), format, LOCALE, BOGOTA_OFFSET);
    } catch {
      // A malformed timestamp must not blank out the whole row it belongs to.
      return EMPTY_PLACEHOLDER;
    }
  }

  private pinToBogota(value: string | Date): string | Date {
    if (typeof value !== 'string' || HAS_ZONE.test(value)) {
      return value;
    }
    return `${value}${BOGOTA_ISO_SUFFIX}`;
  }
}
