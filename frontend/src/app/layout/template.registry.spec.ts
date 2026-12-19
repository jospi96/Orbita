import { TEMPLATE_REGISTRY } from './template.registry';

describe('TEMPLATE_REGISTRY', () => {
  it('loads a layout for every template code', async () => {
    for (const [code, definition] of Object.entries(TEMPLATE_REGISTRY)) {
      expect(definition.code).toBe(code);
      const layout = await definition.layout();
      expect(typeof layout).toBe('function');
    }
  });
});
