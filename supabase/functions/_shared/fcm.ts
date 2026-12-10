import { importPKCS8, SignJWT } from "npm:jose@5";

// Sends pushes through the FCM HTTP v1 API. It needs the Firebase service account JSON (NOT
// google-services.json) in the FCM_SERVICE_ACCOUNT secret. We sign a short-lived JWT with the
// service account key, swap it for a Google OAuth access token, then POST the message.

interface ServiceAccount {
  project_id: string;
  client_email: string;
  private_key: string;
}

let cachedToken: { token: string; exp: number } | null = null;

function serviceAccount(): ServiceAccount {
  const raw = Deno.env.get("FCM_SERVICE_ACCOUNT");
  if (!raw) throw new Error("FCM_SERVICE_ACCOUNT secret is not set");
  const sa = JSON.parse(raw) as ServiceAccount;
  if (!sa.project_id || !sa.client_email || !sa.private_key) {
    throw new Error("FCM_SERVICE_ACCOUNT is missing project_id / client_email / private_key");
  }
  return sa;
}

async function accessToken(sa: ServiceAccount): Promise<string> {
  const now = Math.floor(Date.now() / 1000);
  if (cachedToken && cachedToken.exp > now + 60) return cachedToken.token;

  const key = await importPKCS8(sa.private_key, "RS256");
  const assertion = await new SignJWT({
    scope: "https://www.googleapis.com/auth/firebase.messaging",
  })
    .setProtectedHeader({ alg: "RS256", typ: "JWT" })
    .setIssuer(sa.client_email)
    .setSubject(sa.client_email)
    .setAudience("https://oauth2.googleapis.com/token")
    .setIssuedAt(now)
    .setExpirationTime(now + 3600)
    .sign(key);

  const res = await fetch("https://oauth2.googleapis.com/token", {
    method: "POST",
    headers: { "Content-Type": "application/x-www-form-urlencoded" },
    body: new URLSearchParams({
      grant_type: "urn:ietf:params:oauth:grant-type:jwt-bearer",
      assertion,
    }),
  });
  if (!res.ok) throw new Error(`google token error ${res.status}: ${await res.text()}`);
  const data = await res.json();
  cachedToken = { token: data.access_token, exp: now + (data.expires_in ?? 3600) };
  return cachedToken.token;
}

export interface PushResult {
  ok: boolean;
  status: number;
  body: string;
}

/**
 * Sends one notification to one device token. When `image` is a URL, it becomes a "big picture"
 * push: the system renders it in the background and the app in the foreground (it's also mirrored
 * into `data.image` so the foreground handler can read it). `image` and `data.image` are valid
 * FCM v1 fields — don't add others the API doesn't know, it rejects the whole message.
 */
export async function sendPush(
  token: string,
  title: string,
  body: string,
  data: Record<string, string> = {},
  image?: string,
): Promise<PushResult> {
  const sa = serviceAccount();
  const at = await accessToken(sa);
  const res = await fetch(
    `https://fcm.googleapis.com/v1/projects/${sa.project_id}/messages:send`,
    {
      method: "POST",
      headers: {
        Authorization: `Bearer ${at}`,
        "Content-Type": "application/json",
      },
      body: JSON.stringify({
        message: {
          token,
          notification: { title, body, ...(image ? { image } : {}) },
          android: {
            priority: "HIGH",
            notification: { sound: "default", default_sound: true, ...(image ? { image } : {}) },
          },
          data: image ? { ...data, image } : data,
        },
      }),
    },
  );
  return { ok: res.ok, status: res.status, body: await res.text() };
}

/** True when FCM says the token is gone/invalid, so we should stop pushing to it. */
export function isDeadToken(result: PushResult): boolean {
  if (result.status === 404) return true;
  if (result.status === 400 || result.status === 403) {
    return /UNREGISTERED|INVALID_ARGUMENT|registration-token-not-registered|SenderId mismatch/i
      .test(result.body);
  }
  return false;
}
