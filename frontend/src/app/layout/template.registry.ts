import { Type } from '@angular/core';
import { UiTemplateCode } from '@core/theme/theme.model';

/**
 * Un template decide la forma dell'interfaccia: il layout (barra, navigazione, area contenuti) e lo
 * stile dei componenti condivisi, scritto nel suo foglio sotto [data-template='codice']. Le feature
 * non sanno quale template e' attivo.
 */
export interface TemplateDefinition {
  code: UiTemplateCode;
  name: string;
  /** Componente di layout, caricato solo quando il template serve. Deve contenere un router-outlet. */
  layout: () => Promise<Type<unknown>>;
}

/**
 * Registro dei template. Il tipo Record obbliga a implementare ogni codice previsto dal backend:
 * aggiungere un template = aggiungere qui una voce e la sua cartella in layout/.
 */
export const TEMPLATE_REGISTRY: Record<UiTemplateCode, TemplateDefinition> = {
  PROFESSIONALE: {
    code: 'PROFESSIONALE',
    name: 'Professionale',
    layout: () =>
      import('@layout/professionale/professionale-layout').then((m) => m.ProfessionaleLayout),
  },
  CLASSICO: {
    code: 'CLASSICO',
    name: 'Classico',
    layout: () => import('@layout/classico/classico-layout').then((m) => m.ClassicoLayout),
  },
};
