const API_BASE = import.meta.env.VITE_API_BASE || '';

export async function fetchNews() {
  const res = await fetch(`${API_BASE}/api/news`);
  if (!res.ok) throw new Error('Failed to load news');
  return res.json();
}

export async function fetchArticle(id) {
  const res = await fetch(`${API_BASE}/api/news/${encodeURIComponent(id)}`);
  if (!res.ok) throw new Error('Article not found');
  return res.json();
}

export async function triggerScrape() {
  const res = await fetch(`${API_BASE}/api/scrape`, { method: 'POST' });
  if (!res.ok) throw new Error('Scrape failed');
  return res.json();
}

export async function fetchVapidPublicKey() {
  const res = await fetch(`${API_BASE}/api/push/public-key`);
  if (!res.ok) throw new Error('Failed to fetch VAPID key');
  const data = await res.json();
  return data.publicKey || '';
}

export async function savePushSubscription(subscription) {
  const res = await fetch(`${API_BASE}/api/push/subscribe`, {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify(subscription),
  });
  if (!res.ok) throw new Error('Failed to save push subscription');
  return res.json();
}

export async function sendTestPush() {
  const res = await fetch(`${API_BASE}/api/push/test`, { method: 'POST' });
  if (!res.ok) throw new Error('Failed to send test alert');
  return res.json();
}

export function urlBase64ToUint8Array(base64String) {
  const padding = '='.repeat((4 - (base64String.length % 4)) % 4);
  const base64 = (base64String + padding).replace(/-/g, '+').replace(/_/g, '/');
  const rawData = window.atob(base64);
  const outputArray = new Uint8Array(rawData.length);
  for (let i = 0; i < rawData.length; ++i) {
    outputArray[i] = rawData.charCodeAt(i);
  }
  return outputArray;
}
