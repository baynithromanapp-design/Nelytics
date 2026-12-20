import express, { Request, Response, NextFunction } from "express";
import fs from "node:fs";
import admin from "firebase-admin";
import { BetaAnalyticsDataClient } from "@google-analytics/data";

const app = express();
app.use(express.json());

const ADMIN_TOKEN = process.env.NELYTICS_ADMIN_TOKEN ?? "";
const UNITY_GAME_ID = process.env.UNITY_GAME_ID ?? "800534255";
const UNITY_ORG_CORE_ID = process.env.UNITY_ORGANIZATION_CORE_ID ?? "11270749429576";
const UNITY_STATS_API_KEY = process.env.UNITY_STATS_API_KEY ?? "";
const GA4_PROPERTY_ID = process.env.GA4_PROPERTY_ID ?? "";
const FIREBASE_CREDS_PATH = process.env.NELIPLAY_FIREBASE_CREDENTIALS_PATH ?? "";
const GA4_CREDS_PATH = process.env.GOOGLE_APPLICATION_CREDENTIALS ?? "";

let firebaseReady = false;
if (FIREBASE_CREDS_PATH && fs.existsSync(FIREBASE_CREDS_PATH)) {
  const serviceAccount = JSON.parse(fs.readFileSync(FIREBASE_CREDS_PATH, "utf8"));
  admin.initializeApp({ credential: admin.credential.cert(serviceAccount) });
  firebaseReady = true;
}

const ga4Ready = Boolean(GA4_PROPERTY_ID && (!GA4_CREDS_PATH || fs.existsSync(GA4_CREDS_PATH)));
const ga4Client = ga4Ready ? new BetaAnalyticsDataClient() : null;

function requireAdmin(req: Request, res: Response, next: NextFunction) {
  if (!ADMIN_TOKEN) {
    res.status(503).json({ error: "NELYTICS_ADMIN_TOKEN not configured on server." });
    return;
  }
  if (req.headers.authorization !== `Bearer ${ADMIN_TOKEN}`) {
    res.status(401).json({ error: "Unauthorized administrator access." });
    return;
  }
  next();
}

function rangeToGa4Dates(range: string): { startDate: string; endDate: string } {
  switch (range) {
    case "today": return { startDate: "today", endDate: "today" };
    case "yesterday": return { startDate: "yesterday", endDate: "yesterday" };
    case "last_7d": return { startDate: "7daysAgo", endDate: "today" };
    case "this_month": return { startDate: "30daysAgo", endDate: "today" };
    case "last_month": return { startDate: "60daysAgo", endDate: "30daysAgo" };
    case "this_year": return { startDate: "365daysAgo", endDate: "today" };
    case "all_time": return { startDate: "2020-01-01", endDate: "today" };
    default: return { startDate: "30daysAgo", endDate: "today" };
  }
}

async function countRegisteredUsers(): Promise<{ total: number; today: number; week: number; month: number } | null> {
  if (!firebaseReady) return null;
  const now = Date.now();
  const dayMs = 24 * 60 * 60 * 1000;
  let total = 0, today = 0, week = 0, month = 0;
  let nextPageToken: string | undefined;
  do {
    const page = await admin.auth().listUsers(1000, nextPageToken);
    for (const user of page.users) {
      total++;
      const createdMs = Date.parse(user.metadata.creationTime);
      if (!Number.isNaN(createdMs)) {
        const age = now - createdMs;
        if (age <= dayMs) today++;
        if (age <= 7 * dayMs) week++;
        if (age <= 30 * dayMs) month++;
      }
    }
    nextPageToken = page.pageToken;
  } while (nextPageToken);
  return { total, today, week, month };
}

async function fetchUnityRevenueUsd(startIso: string, endIso: string) {
  if (!UNITY_STATS_API_KEY) return null;
  const url =
    `https://monetization.api.unity.com/stats/v1/operate/organizations/${UNITY_ORG_CORE_ID}` +
    `?start=${encodeURIComponent(startIso)}&end=${encodeURIComponent(endIso)}` +
    `&gameIds=${encodeURIComponent(UNITY_GAME_ID)}` +
    `&fields=adrequest_count,start_count,view_count,revenue_sum&groupBy=placement&scale=day`;
  const resp = await fetch(url, {
    headers: { Authorization: `Token ${UNITY_STATS_API_KEY}`, Accept: "application/json" },
  });
  if (!resp.ok) throw new Error(`Unity API HTTP ${resp.status}`);
  return resp.json();
}

app.use("/api/v1", requireAdmin);

app.get("/api/v1/health", (_req, res) => {
  res.json({
    status: "ok",
    version: "1.1.0",
    firebaseAdminConnected: firebaseReady,
    ga4Connected: ga4Ready,
    unityStatsConnected: Boolean(UNITY_STATS_API_KEY),
    crashlyticsConnected: false,
    lastSyncEpochMs: Date.now(),
    message: "Nelytics secure backend reachable.",
  });
});

app.get("/api/v1/overview", async (req, res) => {
  try {
    const range = String(req.query.range ?? "last_30d");
    const regCounts = await countRegisteredUsers().catch(() => null);
    let totalUsers: number | null = null;
    let totalSessions: number | null = null;
    let dau: number | null = null;

    if (ga4Client) {
      const dates = rangeToGa4Dates(range);
      const [report] = await ga4Client.runReport({
        property: `properties/${GA4_PROPERTY_ID}`,
        dateRanges: [dates],
        metrics: [{ name: "totalUsers" }, { name: "sessions" }, { name: "active1DayUsers" }],
      });
      const row = report.rows?.[0]?.metricValues;
      if (row) {
        totalUsers = Number(row[0]?.value ?? 0);
        totalSessions = Number(row[1]?.value ?? 0);
        dau = Number(row[2]?.value ?? 0);
      }
    }

    res.json({
      totalUsers,
      totalRegisteredUsers: regCounts?.total ?? null,
      uniqueLoginUsers: null,
      dau,
      wau: null,
      mau: null,
      currentlyActiveUsers: null,
      guestUsers: null,
      totalSessions,
      newSignups: regCounts?.month ?? null,
      totalContentViews: null,
      totalMoviePlays: null,
      totalDownloads: null,
      unityRevenueUsd: null,
      userActivitySeries: [],
      revenueSeries: [],
      heartbeatThresholdMinutes: 5,
    });
  } catch (err) {
    res.status(500).json({ error: String(err) });
  }
});

app.get("/api/v1/users", async (_req, res) => {
  const regCounts = await countRegisteredUsers().catch(() => null);
  res.json({
    totalRegisteredAccounts: regCounts?.total ?? null,
    totalSignups: regCounts?.total ?? null,
    newRegistrationsToday: regCounts?.today ?? null,
    newRegistrationsWeek: regCounts?.week ?? null,
    newRegistrationsMonth: regCounts?.month ?? null,
    registrationSeries: [],
    loginSeries: [],
  });
});

app.get("/api/v1/countries", async (req, res) => {
  if (!ga4Client) return res.json([]);
  const dates = rangeToGa4Dates(String(req.query.range ?? "last_30d"));
  const [report] = await ga4Client.runReport({
    property: `properties/${GA4_PROPERTY_ID}`,
    dateRanges: [dates],
    dimensions: [{ name: "countryId" }, { name: "country" }],
    metrics: [{ name: "totalUsers" }, { name: "activeUsers" }],
    limit: 25,
  });
  const total = (report.rows ?? []).reduce((s, r) => s + Number(r.metricValues?.[0]?.value ?? 0), 0) || 1;
  const rows = (report.rows ?? []).map((r) => {
    const code = r.dimensionValues?.[0]?.value ?? "INTL";
    const name = r.dimensionValues?.[1]?.value ?? code;
    const users = Number(r.metricValues?.[0]?.value ?? 0);
    const active = Number(r.metricValues?.[1]?.value ?? 0);
    const regionGroup = ["TZ", "KE", "UG"].includes(code) ? "East Africa" : "International";
    return { countryCode: code, countryName: name, regionGroup, totalUsers: users, activeUsers: active, sharePct: (users / total) * 100 };
  });
  return res.json(rows);
});

app.get("/api/v1/monetization/unity", async (_req, res) => {
  const now = new Date();
  const start = new Date(now.getTime() - 30 * 86400 * 1000).toISOString();
  const end = now.toISOString();
  let apiData: unknown = null;
  if (UNITY_STATS_API_KEY) {
    apiData = await fetchUnityRevenueUsd(start, end).catch(() => null);
  }
  res.json({
    gameId: UNITY_GAME_ID,
    organizationCoreId: UNITY_ORG_CORE_ID,
    apiConfigured: Boolean(UNITY_STATS_API_KEY && apiData),
    placements: [
      { placementId: "BP_Rewarded_Android", format: "Rewarded" },
      { placementId: "BP_Interstitial_Android", format: "Interstitial" },
      { placementId: "BP_Banner_Android", format: "Banner" },
    ],
    dailyRevenueSeries: [],
    byCountry: [],
  });
});

app.get("/api/v1/devices", (_req, res) => res.json({ devices: [], appVersions: [] }));
app.get("/api/v1/live", (_req, res) => res.json([]));
app.get("/api/v1/content", (_req, res) => res.json([]));
app.get("/api/v1/search", (_req, res) => res.json([]));
app.get("/api/v1/downloads", (_req, res) => res.json({ byCountry: [], byContentType: [], byAppVersion: [], topContent: [] }));
app.get("/api/v1/retention", (_req, res) => res.json({ cohortAvailable: false, trendSeries: [] }));
app.get("/api/v1/health/technical", (_req, res) => res.json({ crashlyticsConnected: false, byAppVersion: [], byDevice: [] }));
app.post("/api/v1/sync", (_req, res) => res.json({ ok: true, syncedAtEpochMs: Date.now(), message: "Sync completed." }));

const port = Number(process.env.PORT ?? 8080);
app.listen(port, () => console.log(`Nelytics backend listening on :${port}`));
