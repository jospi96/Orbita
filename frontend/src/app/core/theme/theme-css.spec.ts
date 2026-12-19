import { fontStack, readableOn, themeVariables } from './theme-css';

describe('theme-css', () => {
  it('picks the readable text color for a background', () => {
    expect(readableOn('#FFFFFF')).toBe('#111827');
    expect(readableOn('#4F46E5')).toBe('#FFFFFF');
    expect(readableOn('#FACC15')).toBe('#111827');
  });

  it('turns theme tokens into CSS variables', () => {
    const vars = themeVariables({
      template: 'CLASSICO',
      primaryColor: '#111111',
      secondaryColor: '#EEEEEE',
      backgroundColor: '#F5F6FA',
      surfaceColor: '#FFFFFF',
      textColor: '#1F2937',
      fontFamily: 'Poppins',
      radiusPx: 8,
    });
    expect(vars['--color-on-primary']).toBe('#FFFFFF');
    expect(vars['--color-on-secondary']).toBe('#111827');
    expect(vars['--radius']).toBe('8px');
    expect(vars['--font-family']).toContain("'Poppins'");
  });

  it('does not quote the system font', () => {
    expect(fontStack('system-ui').startsWith('system-ui')).toBe(true);
  });
});
