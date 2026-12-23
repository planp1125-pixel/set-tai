// Pure Web Crypto FCM HTTP v1 sender for Cloudflare Workers (no npm dependencies).
// Sends data-only wake-up pings; message text and private content never pass through FCM.

const SCOPE = "https://www.googleapis.com/auth/firebase.messaging";
const TOKEN_URL = "https://oauth2.googleapis.com/token";

function base64Url(bytes) {
  let binary = "";
  for (let i = 0; i < bytes.length; i++) binary += String.fromCharCode(bytes[i]);
  return btoa(binary).replace(/\+/g, "-").replace(/\//g, "_").replace(/=+$/, "");
}

function base64UrlJson(obj) {
  return base64Url(new TextEncoder().encode(JSON.stringify(obj)));
}

function pemToDer(pem) {
  const clean = pem.replace(/-----[^-]+-----/g, "").replace(/\s+/g, "");
  const binary = atob(clean);
  const bytes = new Uint8Array(binary.length);
  for (let i = 0; i < binary.length; i++) bytes[i] = binary.charCodeAt(i);
  return bytes;
}

export function createFcmSender(serviceAccountJson) {
  if (!serviceAccountJson || typeof serviceAccountJson !== "string") return null;
  let account;
  try {
    account = JSON.parse(serviceAccountJson);
  } catch {
    return null;
  }
  const { project_id: projectId, client_email: clientEmail, private_key: privateKeyPem } = account;
  if (!projectId || !clientEmail || !privateKeyPem) return null;

  let signingKey = null;
  let cachedToken = null;
  let tokenExpiresAt = 0;

  async function getAccessToken() {
    const now = Date.now();
    if (cachedToken && now < tokenExpiresAt - 60_000) return cachedToken;
    if (!signingKey) {
      signingKey = await crypto.subtle.importKey(
        "pkcs8",
        pemToDer(privateKeyPem),
        { name: "RSASSA-PKCS1-v1_5", hash: "SHA-256" },
        false,
        ["sign"],
      );
    }
    const iat = Math.floor(now / 1000);
    const exp = iat + 3600;
    const unsigned = `${base64UrlJson({ alg: "RS256", typ: "JWT" })}.${base64UrlJson({
      iss: clientEmail,
      scope: SCOPE,
      aud: TOKEN_URL,
      iat,
      exp,
    })}`;
    const signature = new Uint8Array(
      await crypto.subtle.sign("RSASSA-PKCS1-v1_5", signingKey, new TextEncoder().encode(unsigned)),
    );
    const assertion = `${unsigned}.${base64Url(signature)}`;
    const response = await fetch(TOKEN_URL, {
      method: "POST",
      headers: { "Content-Type": "application/x-www-form-urlencoded" },
      body: `grant_type=${encodeURIComponent("urn:ietf:params:oauth:grant-type:jwt-bearer")}&assertion=${encodeURIComponent(assertion)}`,
    });
    if (!response.ok) throw new Error(`OAuth token failed (${response.status})`);
    const body = await response.json();
    cachedToken = body.access_token;
    tokenExpiresAt = now + (Number(body.expires_in) || 3000) * 1000;
    return cachedToken;
  }

  return async function sendPush(token, data) {
    const accessToken = await getAccessToken();
    const stringData = {};
    for (const [key, value] of Object.entries(data ?? {})) {
      if (value != null) stringData[key] = String(value);
    }
    const response = await fetch(`https://fcm.googleapis.com/v1/projects/${projectId}/messages:send`, {
      method: "POST",
      headers: {
        Authorization: `Bearer ${accessToken}`,
        "Content-Type": "application/json",
      },
      body: JSON.stringify({
        message: {
          token,
          android: { priority: "HIGH" },
          data: stringData,
        },
      }),
    });
    if (response.ok) return { ok: true, unregistered: false };
    const text = await response.text().catch(() => "");
    const unregistered = response.status === 404 || text.includes("UNREGISTERED") || text.includes("INVALID_ARGUMENT");
    return { ok: false, unregistered };
  };
}
