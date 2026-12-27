// v10.56 "Sign in with Google": verify a Google ID token (RS256 JWT) without any SDK.
// The app gets the token from Android Credential Manager; the server checks Google's signature, issuer, audience
// (our OAuth web client ID) and expiry, and only then trusts the stable account id `sub`. Nothing else is stored.

const GOOGLE_CERTS = "https://www.googleapis.com/oauth2/v3/certs";
const ISSUERS = new Set(["accounts.google.com", "https://accounts.google.com"]);
let cached = { keys: null, until: 0 };

export class GoogleTokenError extends Error {}

function b64urlBytes(part) {
  const base64 = part.replaceAll("-", "+").replaceAll("_", "/") + "===".slice((part.length + 3) % 4);
  return Uint8Array.from(atob(base64), (c) => c.charCodeAt(0));
}

function b64urlJson(part) {
  return JSON.parse(new TextDecoder().decode(b64urlBytes(part)));
}

/** Google's current signing keys, cached for as long as Google's Cache-Control says (at most a day). */
export async function googleKeys(fetcher = fetch, now = Date.now()) {
  if (cached.keys && now < cached.until) return cached.keys;
  const response = await fetcher(GOOGLE_CERTS);
  if (!response.ok) throw new GoogleTokenError("Google keys unavailable.");
  const { keys } = await response.json();
  const maxAge = Number(/max-age=(\d+)/.exec(response.headers?.get?.("Cache-Control") ?? "")?.[1] ?? 3600);
  cached = { keys, until: now + Math.min(maxAge, 86_400) * 1000 };
  return keys;
}

export function clearGoogleKeyCache() { cached = { keys: null, until: 0 }; }

/**
 * Returns { sub, email } when [token] is a valid Google ID token for one of [clientIds]; throws GoogleTokenError otherwise.
 * [keys] lets tests pass their own JWKS.
 */
export async function verifyGoogleIdToken(token, clientIds, { keys = null, fetcher = fetch, now = Date.now() } = {}) {
  if (!clientIds?.length) throw new GoogleTokenError("Google sign-in is not set up on this server.");
  if (typeof token !== "string" || token.length > 4000) throw new GoogleTokenError("Invalid Google token.");
  const parts = token.split(".");
  if (parts.length !== 3) throw new GoogleTokenError("Invalid Google token.");
  let header, claims;
  try { header = b64urlJson(parts[0]); claims = b64urlJson(parts[1]); } catch { throw new GoogleTokenError("Invalid Google token."); }
  if (header.alg !== "RS256" || typeof header.kid !== "string") throw new GoogleTokenError("Invalid Google token.");
  const jwk = (keys ?? await googleKeys(fetcher, now)).find((k) => k.kid === header.kid);
  if (!jwk) throw new GoogleTokenError("Unknown Google key.");
  const key = await crypto.subtle.importKey("jwk", { kty: jwk.kty, n: jwk.n, e: jwk.e, alg: "RS256", ext: true },
    { name: "RSASSA-PKCS1-v1_5", hash: "SHA-256" }, false, ["verify"]);
  const ok = await crypto.subtle.verify("RSASSA-PKCS1-v1_5", key, b64urlBytes(parts[2]),
    new TextEncoder().encode(parts[0] + "." + parts[1]));
  if (!ok) throw new GoogleTokenError("Google signature check failed.");
  const audiences = Array.isArray(claims.aud) ? claims.aud : [claims.aud];
  if (!ISSUERS.has(claims.iss)) throw new GoogleTokenError("Wrong token issuer.");
  if (!audiences.some((a) => clientIds.includes(a))) throw new GoogleTokenError("Token is for another app.");
  const skew = 60;
  if (typeof claims.exp !== "number" || claims.exp + skew < now / 1000) throw new GoogleTokenError("Google token expired.");
  if (typeof claims.iat === "number" && claims.iat - skew > now / 1000) throw new GoogleTokenError("Google token from the future.");
  if (typeof claims.sub !== "string" || !/^[0-9A-Za-z_-]{1,255}$/.test(claims.sub)) throw new GoogleTokenError("Invalid Google account.");
  return { sub: claims.sub, email: typeof claims.email === "string" ? claims.email : null };
}
