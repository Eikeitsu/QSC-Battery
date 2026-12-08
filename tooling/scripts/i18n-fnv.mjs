/**
 * Return the lowercase, zero-padded 32-bit FNV-1a hash of UTF-8 bytes.
 *
 * Strings are encoded as UTF-8. Uint8Array and Buffer inputs are hashed as-is,
 * which lets callers hash the exact bytes of a published locale file.
 */
export function fnv1aHex32(str) {
  const bytes =
    typeof str === "string" ? new TextEncoder().encode(str) : new Uint8Array(str);
  let hash = 0x811c9dc5;
  for (const byte of bytes) {
    hash ^= byte;
    hash = Math.imul(hash, 0x01000193) >>> 0;
  }
  return hash.toString(16).padStart(8, "0");
}
