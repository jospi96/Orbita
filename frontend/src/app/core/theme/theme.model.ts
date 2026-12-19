import { ThemeResponse } from '@core/api/generated/models';

/** Codici dei template grafici, presi dal contratto OpenAPI. */
export type UiTemplateCode = ThemeResponse['template'];

/** Valori che decidono l'aspetto: quelli salvati o quelli in prova nell'editor. */
export type ThemeTokens = Pick<
  ThemeResponse,
  | 'template'
  | 'primaryColor'
  | 'secondaryColor'
  | 'backgroundColor'
  | 'surfaceColor'
  | 'textColor'
  | 'fontFamily'
  | 'radiusPx'
>;

/** Font proposti nell'editor. I web font si caricano da Google Fonts solo quando servono. */
export const FONT_CHOICES: readonly { family: string; webFont: boolean }[] = [
  { family: 'Inter', webFont: true },
  { family: 'Poppins', webFont: true },
  { family: 'Lato', webFont: true },
  { family: 'Montserrat', webFont: true },
  { family: 'Playfair Display', webFont: true },
  { family: 'system-ui', webFont: false },
];
