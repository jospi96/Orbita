import { MIN_PASSWORD_LENGTH, generatePassword } from './password';

describe('generatePassword', () => {
  it('makes different passwords, long enough and without look-alike characters', () => {
    const made = new Set(Array.from({ length: 50 }, generatePassword));
    expect(made.size).toBe(50);
    for (const password of made) {
      expect(password.length).toBeGreaterThanOrEqual(MIN_PASSWORD_LENGTH);
      expect(password).not.toMatch(/[0O1lI]/);
    }
  });
});
