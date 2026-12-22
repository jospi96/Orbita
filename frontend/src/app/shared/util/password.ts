/** Lunghezza minima accettata dal backend. */
export const MIN_PASSWORD_LENGTH = 10;

// Senza i caratteri che si confondono quando si detta la password: 0/O, 1/l/I.
const ALPHABET = 'abcdefghijkmnpqrstuvwxyzABCDEFGHJKLMNPQRSTUVWXYZ23456789';
const GENERATED_LENGTH = 14;

/** Password casuale da comunicare a un utente nuovo. */
export function generatePassword(): string {
  let password = '';
  while (password.length < GENERATED_LENGTH) {
    const [value] = crypto.getRandomValues(new Uint8Array(1));
    // I valori oltre l'ultimo multiplo intero renderebbero alcuni caratteri più probabili.
    if (value < 256 - (256 % ALPHABET.length)) {
      password += ALPHABET[value % ALPHABET.length];
    }
  }
  return password;
}
