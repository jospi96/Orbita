import { operatorColor } from './operator-colors';

describe('operatorColor', () => {
  it('keeps a saved color and cycles the palette otherwise', () => {
    expect(operatorColor('#123456', 0)).toBe('#123456');
    expect(operatorColor(null, 1)).toBe('#2563EB');
    expect(operatorColor(null, 9)).toBe(operatorColor(null, 1));
  });
});
