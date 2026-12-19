import { NgComponentOutlet } from '@angular/common';
import { ChangeDetectionStrategy, Component, Type, effect, inject, signal } from '@angular/core';
import { ThemeService } from '@core/theme/theme.service';
import { TEMPLATE_REGISTRY } from './template.registry';

/**
 * Layout delle rotte: mostra il layout del template scelto nel tema e lo cambia al volo quando il
 * tema cambia (anche durante l'anteprima nelle impostazioni).
 */
@Component({
  selector: 'app-template-host',
  imports: [NgComponentOutlet],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    @if (layout(); as component) {
      <ng-container *ngComponentOutlet="component" />
    }
  `,
})
export class TemplateHost {
  protected readonly layout = signal<Type<unknown> | null>(null);

  constructor() {
    const theme = inject(ThemeService);
    effect(() => {
      const definition = TEMPLATE_REGISTRY[theme.template()];
      void definition.layout().then((component) => this.layout.set(component));
    });
  }
}
