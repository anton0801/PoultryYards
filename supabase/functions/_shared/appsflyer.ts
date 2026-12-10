// Forwards a Keitaro conversion to AppsFlyer as an S2S in-app event (server-to-server), the Deno
// port of the old PHP bridge. It is simpler here: our tracker link already carries the real
// AppsFlyer id as external_id, Keitaro stores it and sends it back in the postback, so the postback
// hands us the appsflyer_id directly — there is no click_id↔af_id table and no /register endpoint.
//
// Auth mirrors the PHP: a UUID-shaped key is an S2S token and hits api3; anything else is treated
// as a legacy dev key and hits api2. Set AF_S2S_KEY (and optionally AF_APP_ID) to override; with
// nothing set it falls back to the app's dev key, which already ships inside the APK.

const DEFAULT_KEY = "9kbLHWecWGRNvAN9jdEt3G"; // the app's AppsFlyer dev key (public in the APK)
const DEFAULT_APP_ID = "com.yardspoul.poultryyards";

// Keitaro status → AppsFlyer event name.
export const AF_EVENT: Record<string, string> = {
  registration: "af_complete_registration",
  reg: "af_complete_registration",
  lead: "af_complete_registration",
  signup: "af_complete_registration",
  purchase: "af_purchase",
  deposit: "af_purchase",
  dep: "af_purchase",
  sale: "af_purchase",
  ftd: "af_purchase",
};

export interface AfEvent {
  appsFlyerId: string;
  eventName: string;
  revenue?: string;
  currency?: string;
  transactionId?: string;
  advertisingId?: string | null;
  bundleId?: string | null;
}

export interface AfResult {
  ok: boolean;
  code: number;
  body: string;
}

export async function sendAppsFlyerEvent(ev: AfEvent): Promise<AfResult> {
  const key = Deno.env.get("AF_S2S_KEY") || DEFAULT_KEY;
  const appId = ev.bundleId || Deno.env.get("AF_APP_ID") || DEFAULT_APP_ID;

  // eventValue carries revenue / currency / order id; AppsFlyer wants a single space when empty.
  const value: Record<string, string> = {};
  const currency = (ev.currency || "").toUpperCase();
  if (ev.revenue && !Number.isNaN(Number(ev.revenue))) {
    value.af_revenue = ev.revenue;
    if (currency) value.af_currency = currency;
  }
  if (ev.transactionId) value.af_order_id = ev.transactionId;

  const payload: Record<string, unknown> = {
    appsflyer_id: ev.appsFlyerId,
    eventName: ev.eventName,
    eventValue: Object.keys(value).length ? JSON.stringify(value) : " ",
    bundleIdentifier: appId,
  };
  if (currency) payload.eventCurrency = currency;
  if (ev.advertisingId) payload.advertising_id = ev.advertisingId;

  const isToken = /^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$/i.test(key);
  const base = isToken
    ? "https://api3.appsflyer.com/inappevent/"
    : "https://api2.appsflyer.com/inappevent/";

  try {
    const res = await fetch(base + encodeURIComponent(appId), {
      method: "POST",
      headers: {
        "Content-Type": "application/json",
        "accept": "application/json",
        "authentication": key,
      },
      body: JSON.stringify(payload),
    });
    const body = await res.text();
    return { ok: res.status === 200, code: res.status, body: body.slice(0, 500) };
  } catch (e) {
    return { ok: false, code: 0, body: String(e) };
  }
}
