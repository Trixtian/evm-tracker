/** The EVM indicators the interface can name. */
export type EvmMetricKey =
  | 'BAC'
  | 'PV'
  | 'EV'
  | 'AC'
  | 'CV'
  | 'SV'
  | 'CPI'
  | 'SPI'
  | 'EAC'
  | 'VAC';

export interface EvmMetricDefinition {
  /** Acronym shown next to the value. */
  readonly acronym: EvmMetricKey;
  /** Canonical English term the acronym stands for. */
  readonly englishName: string;
  /** The same concept in Spanish, which is the language of the interface. */
  readonly spanishName: string;
}

/**
 * Single source of truth for the acronym help.
 *
 * Deliberately just the names: an explanation of the formula belongs in documentation, not in
 * a tooltip that pops over the number the user is trying to read.
 */
export const EVM_GLOSSARY: Readonly<Record<EvmMetricKey, EvmMetricDefinition>> = {
  BAC: {
    acronym: 'BAC',
    englishName: 'Budget at Completion',
    spanishName: 'Presupuesto hasta la conclusión'
  },
  PV: {
    acronym: 'PV',
    englishName: 'Planned Value',
    spanishName: 'Valor planificado'
  },
  EV: {
    acronym: 'EV',
    englishName: 'Earned Value',
    spanishName: 'Valor ganado'
  },
  AC: {
    acronym: 'AC',
    englishName: 'Actual Cost',
    spanishName: 'Costo real'
  },
  CV: {
    acronym: 'CV',
    englishName: 'Cost Variance',
    spanishName: 'Variación de costo'
  },
  SV: {
    acronym: 'SV',
    englishName: 'Schedule Variance',
    spanishName: 'Variación de cronograma'
  },
  CPI: {
    acronym: 'CPI',
    englishName: 'Cost Performance Index',
    spanishName: 'Índice de desempeño del costo'
  },
  SPI: {
    acronym: 'SPI',
    englishName: 'Schedule Performance Index',
    spanishName: 'Índice de desempeño del cronograma'
  },
  EAC: {
    acronym: 'EAC',
    englishName: 'Estimate at Completion',
    spanishName: 'Estimación a la conclusión'
  },
  VAC: {
    acronym: 'VAC',
    englishName: 'Variance at Completion',
    spanishName: 'Variación a la conclusión'
  }
};
