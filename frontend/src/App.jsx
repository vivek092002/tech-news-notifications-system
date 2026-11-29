import { useEffect, useState } from 'react';
import {
  fetchArticle,
  fetchNews,
  fetchVapidPublicKey,
  savePushSubscription,
  sendTestPush,
  triggerScrape,
  urlBase64ToUint8Array,
} from './api';

function getArticleIdFromPath(pathname) {
  const match = pathname.match(/^\/news\/([^/]+)$/);
  return match ? decodeURIComponent(match[1]) : null;
}

export default function App() {
  const [articleId, setArticleId] = useState(() => getArticleIdFromPath(window.location.pathname));
  const [articles, setArticles] = useState([]);
  const [activeArticle, setActiveArticle] = useState(null);
  const [loading, setLoading] = useState(true);
  const [scraping, setScraping] = useState(false);
  const [pushStatus, setPushStatus] = useState('idle');
  const [error, setError] = useState('');

  useEffect(() => {
    const onPopState = () => setArticleId(getArticleIdFromPath(window.location.pathname));
    window.addEventListener('popstate', onPopState);
    return () => window.removeEventListener('popstate', onPopState);
  }, []);

  useEffect(() => {
    if ('Notification' in window && Notification.permission === 'granted') {
      setPushStatus('enabled');
    } else if ('Notification' in window && Notification.permission === 'denied') {
      setPushStatus('blocked');
    }
  }, []);

  useEffect(() => {
    setError('');
    setLoading(true);
    if (articleId) {
      fetchArticle(articleId)
        .then(setActiveArticle)
        .catch((err) => setError(err.message))
        .finally(() => setLoading(false));
    } else {
      fetchNews()
        .then(setArticles)
        .catch((err) => setError(err.message))
        .finally(() => setLoading(false));
    }
  }, [articleId]);

  function navigateTo(path) {
    window.history.pushState({}, '', path);
    setArticleId(getArticleIdFromPath(path));
  }

  async function handleEnablePush() {
    if (!('serviceWorker' in navigator) || !('PushManager' in window)) {
      setError('Push notifications are not supported in this browser. On iOS, add this app to Home Screen first.');
      return;
    }

    try {
      setPushStatus('subscribing');
      setError('');
      const permission = await Notification.requestPermission();
      if (permission !== 'granted') {
        setPushStatus('blocked');
        return;
      }

      const publicKey = await fetchVapidPublicKey();
      if (!publicKey) {
        setError('Backend VAPID_PUBLIC_KEY is not configured yet.');
        setPushStatus('idle');
        return;
      }

      const registration = await navigator.serviceWorker.ready;
      const existing = await registration.pushManager.getSubscription();
      const subscription =
        existing ||
        (await registration.pushManager.subscribe({
          userVisibleOnly: true,
          applicationServerKey: urlBase64ToUint8Array(publicKey),
        }));

      await savePushSubscription(subscription.toJSON());
      setPushStatus('enabled');
    } catch (err) {
      setError(err.message || 'Could not enable push notifications');
      setPushStatus('idle');
    }
  }

  async function handleScrapeNow() {
    try {
      setScraping(true);
      setError('');
      await triggerScrape();
      const updated = await fetchNews();
      setArticles(updated);
    } catch (err) {
      setError(err.message);
    } finally {
      setScraping(false);
    }
  }

  async function handleTestPush() {
    try {
      setError('');
      await sendTestPush();
    } catch (err) {
      setError(err.message);
    }
  }

  return (
    <div className="container">
      <header className="header">
        <div className="brand" onClick={() => navigateTo('/')}>
          <span className="badge">TLDR</span>
          <h1>Tech News Alerts</h1>
        </div>

        <div className="actions">
          <button
            className={`btn ${pushStatus === 'enabled' ? 'btn-success' : 'btn-primary'}`}
            onClick={handleEnablePush}
            disabled={pushStatus === 'subscribing'}
          >
            {pushStatus === 'enabled'
              ? 'Alerts Enabled'
              : pushStatus === 'subscribing'
              ? 'Enabling...'
              : pushStatus === 'blocked'
              ? 'Notifications Blocked'
              : 'Enable Mobile Alerts'}
          </button>

          {!articleId && (
            <>
              <button className="btn btn-secondary" onClick={handleScrapeNow} disabled={scraping}>
                {scraping ? 'Checking...' : 'Check Now'}
              </button>
              {pushStatus === 'enabled' && (
                <button className="btn btn-secondary" onClick={handleTestPush}>
                  Send Test Alert
                </button>
              )}
            </>
          )}
        </div>
      </header>

      {error && <div className="error-banner">{error}</div>}

      {loading ? (
        <p className="status-text">Loading...</p>
      ) : articleId && activeArticle ? (
        <article className="reader-card">
          <button className="back-link" onClick={() => navigateTo('/')}>
            ← Back to Feed
          </button>
          <h2>{activeArticle.title}</h2>
          <p className="meta">
            {new Date(activeArticle.createdAt).toLocaleString()}
          </p>
          <div className="summary-box">
            <strong>50-Word Summary:</strong>
            <p>{activeArticle.summary50w}</p>
          </div>
          <div className="full-content">
            {activeArticle.fullContent.split('\n\n').map((para, idx) => (
              <p key={idx}>{para}</p>
            ))}
          </div>
          <a
            className="btn btn-primary source-link"
            href={activeArticle.sourceUrl}
            target="_blank"
            rel="noopener noreferrer"
          >
            Read Original Article ↗
          </a>
        </article>
      ) : (
        <main className="feed-list">
          {articles.length === 0 ? (
            <p className="status-text">
              No articles yet. Click <strong>Check Now</strong> to scrape tldr.tech!
            </p>
          ) : (
            articles.map((item) => (
              <div
                key={item.id}
                className="feed-card"
                onClick={() => navigateTo(`/news/${item.id}`)}
              >
                <h2>{item.title}</h2>
                <p className="summary">{item.summary50w}</p>
                <div className="card-footer">
                  <span>{new Date(item.createdAt).toLocaleString()}</span>
                  <span className="read-more">Read full story →</span>
                </div>
              </div>
            ))
          )}
        </main>
      )}
    </div>
  );
}
