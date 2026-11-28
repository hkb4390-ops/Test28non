const FIREBASE_DB_URL = "https://hrrytest-93e08-default-rtdb.firebaseio.com";
const ADMIN_UID = "oRbOQHbtK0P34zPCcRY7dIFrYoy2";
const FCM_VAPID_KEY = "BBp0narSX4-jbSgYTbSppZ2elmtw9LMI7GYfHx4vo_vopGsu2mVgWzZjDAczWb2L73yDwXjNS92kOyaAAYJdErI";
const APP_NAME = 'hrry.test';
const optionLetters = ['A','B','C','D'];
const DEVICE_STORAGE_KEY = 'hrry_device_id';

const firebaseConfig = {
  apiKey: "AIzaSyBCDdMajZCqD9BeoBNWUVdtYxEYebswTYs",
  authDomain: "hrrytest-93e08.firebaseapp.com",
  databaseURL: FIREBASE_DB_URL,
  projectId: "hrrytest-93e08",
  storageBucket: "hrrytest-93e08.firebasestorage.app",
  messagingSenderId: "361191015652",
  appId: "1:361191015652:android:77a2dda654384a8ea518f1"
};

let auth = null;
let rtdb = null;
if (typeof firebase !== 'undefined') {
  if (!firebase.apps.length) firebase.initializeApp(firebaseConfig);
  auth = firebase.auth();
  rtdb = firebase.database();
}

let authMode = 'signin';
let firebaseUser = null;
let currentUser = null;
let currentTestQuestions = [], currentIndex = 0, userAnswers = [], revealedAnswers = [];
let timeTakenSeconds = 0, timerInterval = null;
let activeSubjectId = null, activeSubjectName = "", activeChapterId = null, activeChapterName = "";
let activeTestId = null, activeTestName = "";
let questionVoiceLastKey = "", questionVoiceTimer = null, questionVoiceVoices = [];
let questionVoiceAudio = null, questionVoiceQueueToken = 0;
let autoVoiceEnabled = localStorage.getItem('hrry_auto_voice') !== 'false';
let presenceInterval = null, presenceStarted = false;
let leaderboardListenerAttached = false, metricsListenersAttached = false, userListenerRef = null;
let cachedSubjectsCount = 0, cachedQuestionsCount = 0;

const $ = id => document.getElementById(id);
const esc = s => String(s ?? '').replace(/[&<>"']/g, c => ({'&':'&amp;','<':'&lt;','>':'&gt;','"':'&quot;',"'":'&#39;'}[c]));
const safeUrl = u => /^https?:\/\//i.test(u || '') ? esc(u) : '';
const getCenterLoaderHTML = () => `<div class="center-loader-box"><div class="loader-spinner"></div><div class="loader-text">Please wait loading...</div></div>`;

function historyStorageKey() {
  return currentUser?.uid ? `harry_history_${currentUser.uid}` : 'harry_history';
}
function attemptsStorageKey() {
  return currentUser?.uid ? `harry_test_attempts_${currentUser.uid}` : 'harry_test_attempts_count';
}
function getHistory() {
  try { return JSON.parse(localStorage.getItem(historyStorageKey()) || '[]'); }
  catch (e) { return []; }
}
function saveHistoryLocal(list) {
  localStorage.setItem(historyStorageKey(), JSON.stringify(list));
}
function getAttemptsMap() {
  try { return JSON.parse(localStorage.getItem(attemptsStorageKey()) || '{}'); }
  catch (e) { return {}; }
}
function saveAttemptsMap(map) {
  localStorage.setItem(attemptsStorageKey(), JSON.stringify(map));
}

/* ===== DEVICE ID ===== */
function cryptoRandomId() {
  if (window.crypto && crypto.getRandomValues) {
    const a = new Uint32Array(4); crypto.getRandomValues(a);
    return Array.from(a).map(x => x.toString(36)).join('');
  }
  return Date.now().toString(36) + Math.random().toString(36).slice(2);
}
function getDeviceId() {
  let id = localStorage.getItem(DEVICE_STORAGE_KEY);
  if (!id) { id = 'web_' + cryptoRandomId(); localStorage.setItem(DEVICE_STORAGE_KEY, id); }
  return id;
}
function userDbPath() {
  return currentUser?.uid ? `users/${currentUser.uid}` : `users/${encodeURIComponent(getDeviceId())}`;
}

/* ===== AUTHENTICATION (EMAIL/PASSWORD + GOOGLE) ===== */
function setAuthStatus(msg, type = 'error') {
  const box = $('auth-status-msg');
  if (!box) return;
  if (!msg) { box.className = 'auth-status-msg'; box.innerText = ''; return; }
  box.className = `auth-status-msg ${type}`;
  box.innerText = msg;
}

function setAuthMode(mode) {
  authMode = mode === 'signup' ? 'signup' : 'signin';
  $('tab-signin').classList.toggle('active', authMode === 'signin');
  $('tab-signup').classList.toggle('active', authMode === 'signup');
  $('signup-name-wrap').style.display = authMode === 'signup' ? 'block' : 'none';
  $('email-auth-btn').innerText = authMode === 'signup' ? '🚀 Create Account & Continue' : '🚀 Sign In with Email';
  setAuthStatus('');
}

async function submitEmailAuth() {
  if (!auth) return setAuthStatus('Firebase लोड नहीं हो सका। कृपया इंटरनेट जांचकर पेज रिफ्रेश करें।', 'error');
  const email = ($('auth-email-input')?.value || '').trim();
  const password = $('auth-password-input')?.value || '';
  const name = ($('auth-name-input')?.value || '').trim();

  if (!email) return setAuthStatus('कृपया अपना Email दर्ज करें।', 'error');
  if (!password || password.length < 6) return setAuthStatus('Password कम से कम 6 अक्षरों का होना चाहिए।', 'error');

  if (authMode === 'signup') {
    if (!name) return setAuthStatus('कृपया अपना पूरा नाम दर्ज करें।', 'error');
    setAuthStatus('Account बनाया जा रहा है...', 'success');
    try {
      const cred = await auth.createUserWithEmailAndPassword(email, password);
      await cred.user.updateProfile({ displayName: name });
      await rtdb.ref(`users/${cred.user.uid}`).update({
        uid: cred.user.uid,
        name,
        email,
        deviceId: getDeviceId(),
        coins: 0,
        appName: APP_NAME,
        createdAt: Date.now()
      });
    } catch (err) {
      setAuthStatus(formatAuthError(err), 'error');
    }
  } else {
    setAuthStatus('Sign in हो रहा है...', 'success');
    try {
      await auth.signInWithEmailAndPassword(email, password);
    } catch (err) {
      setAuthStatus(formatAuthError(err), 'error');
    }
  }
}

async function signInWithGoogle() {
  if (!auth) return setAuthStatus('Firebase लोड नहीं हो सका। कृपया इंटरनेट जांचकर पेज रिफ्रेश करें।', 'error');
  setAuthStatus('Google Sign-In खुल रहा है...', 'success');
  try {
    const provider = new firebase.auth.GoogleAuthProvider();
    provider.setCustomParameters({ prompt: 'select_account' });
    await auth.signInWithPopup(provider);
  } catch (err) {
    setAuthStatus(formatAuthError(err), 'error');
  }
}

function formatAuthError(err) {
  const code = err?.code || '';
  if (code === 'auth/invalid-email') return 'यह Email address सही नहीं है।';
  if (code === 'auth/user-not-found' || code === 'auth/invalid-credential' || code === 'auth/wrong-password') {
    return 'Email या Password गलत है। नया account बनाने के लिए "Create Account" चुनें।';
  }
  if (code === 'auth/email-already-in-use') return 'यह Email पहले से registered है। "Sign In" tab से login करें।';
  if (code === 'auth/weak-password') return 'Password कम से कम 6 characters का रखें।';
  if (code === 'auth/popup-closed-by-user') return 'Google Sign-In popup बंद कर दिया गया।';
  if (code === 'auth/unauthorized-domain') {
    return `Domain "${window.location.hostname}" Firebase Authorized Domains में जोड़ें, या Email & Password से Sign In करें।`;
  }
  return err?.message || 'Sign in असफल रहा। कृपया पुनः प्रयास करें।';
}

async function signOutUser() {
  stopQuestionVoice();
  clearInterval(timerInterval);
  if (userListenerRef) { userListenerRef.off(); userListenerRef = null; }
  await auth.signOut();
}

async function saveUserDataToCloud(extra = {}) {
  if (!currentUser?.uid) return false;
  const payload = {
    uid: currentUser.uid,
    deviceId: getDeviceId(),
    name: currentUser.name || 'Student',
    email: currentUser.email || '',
    photoUrl: currentUser.photoUrl || '',
    coins: Number(currentUser.coins || 0),
    history: getHistory().slice(0, 100),
    attempts: getAttemptsMap(),
    lastSyncAt: Date.now(),
    appName: APP_NAME,
    ...extra
  };
  try {
    await rtdb.ref(userDbPath()).update(payload);
    return true;
  } catch (e) {
    console.warn('Cloud sync failed:', e?.message);
    return false;
  }
}

/* ===== PRESENCE & FCM ===== */
async function syncUserPresence() {
  if (!currentUser?.uid) return;
  const now = Date.now();
  try {
    await rtdb.ref(userDbPath()).update({
      uid: currentUser.uid,
      deviceId: getDeviceId(),
      appName: APP_NAME,
      name: currentUser.name || 'Student',
      email: currentUser.email || '',
      online: true,
      lastOnline: now,
      lastSeen: now,
      userAgent: navigator.userAgent.slice(0, 250)
    });
  } catch (e) {}
}

function startPresence() {
  if (presenceStarted) return;
  presenceStarted = true;
  if (currentUser?.uid) {
    try {
      rtdb.ref(userDbPath()).onDisconnect().update({
        online: false,
        lastOnline: firebase.database.ServerValue.TIMESTAMP
      });
    } catch (e) {}
  }
  syncUserPresence();
  presenceInterval = setInterval(syncUserPresence, 20000);
}

async function initFcmPush() {
  try {
    if (!('Notification' in window) || !('serviceWorker' in navigator) || !firebase.messaging?.isSupported?.()) return;
    if (Notification.permission === 'denied') return;
    const reg = await navigator.serviceWorker.register('/firebase-messaging-sw.js');
    if (Notification.permission === 'granted') {
      const messaging = firebase.messaging();
      const token = await messaging.getToken({ vapidKey: FCM_VAPID_KEY, serviceWorkerRegistration: reg });
      if (token && currentUser?.uid) {
        await rtdb.ref(userDbPath()).update({ fcmToken: token, fcmUpdatedAt: Date.now() });
      }
    }
  } catch (e) {
    // Silent fallback when push is unavailable in preview iframe
  }
}

/* ===== INIT & AUTH STATE ===== */
window.onload = function () {
  initQuestionVoice();
  getDeviceId();
  updateAutoVoiceBtn();
};

if (!auth) {
  setAuthStatus('Firebase कनेक्शन लोड नहीं हुआ। कृपया इंटरनेट जांचकर रिफ्रेश करें।', 'error');
} else auth.onAuthStateChanged(async user => {
  firebaseUser = user;
  if (!user) {
    currentUser = null;
    if (presenceInterval) { clearInterval(presenceInterval); presenceInterval = null; presenceStarted = false; }
    if (userListenerRef) { userListenerRef.off(); userListenerRef = null; }
    switchScreen('profile-setup-screen');
    setAuthStatus('');
    return;
  }

  const fallbackName = user.displayName || (user.email ? user.email.split('@')[0] : 'Student');
  currentUser = {
    uid: user.uid,
    deviceId: getDeviceId(),
    name: fallbackName,
    email: user.email || '',
    photoUrl: user.photoURL || '',
    coins: 0
  };

  // Load cloud profile once & keep real-time listener synced
  try {
    const snap = await rtdb.ref(userDbPath()).once('value');
    const cloud = snap.val() || {};
    currentUser.name = cloud.name || fallbackName;
    currentUser.coins = Number(cloud.coins || 0);
    currentUser.photoUrl = user.photoURL || cloud.photoUrl || '';

    if (Array.isArray(cloud.history) && cloud.history.length > 0 && getHistory().length === 0) {
      saveHistoryLocal(cloud.history);
    }
    if (cloud.attempts && Object.keys(getAttemptsMap()).length === 0) {
      saveAttemptsMap(cloud.attempts);
    }
  } catch (e) {}

  await saveUserDataToCloud({ profileUpdatedAt: Date.now() });

  if (userListenerRef) userListenerRef.off();
  userListenerRef = rtdb.ref(userDbPath());
  userListenerRef.on('value', s => {
    const d = s.val();
    if (!d || !currentUser) return;
    if (typeof d.coins === 'number') {
      currentUser.coins = d.coins;
      const coinEl = $('user-coins-val');
      if (coinEl) coinEl.innerText = d.coins;
    }
  });

  showHomeScreen();
  startPresence();
  initFcmPush();
});

document.addEventListener('visibilitychange', () => {
  if (document.hidden) stopQuestionVoice();
});

async function fetchFromDB(path) {
  try {
    const snap = await rtdb.ref(path).once('value');
    return snap.val() || {};
  } catch (e) {
    console.error("Fetch error:", e);
    return {};
  }
}

function switchScreen(id) {
  document.querySelectorAll('.screen').forEach(s => s.classList.remove('active'));
  $(id).classList.add('active');
}

/* ===== HOME ===== */
function showHomeScreen() {
  if (!currentUser) return switchScreen('profile-setup-screen');
  switchScreen('home-screen');
  $('dash-username').innerText = currentUser.name;
  $('dash-userphone').innerText = currentUser.email || 'Signed In';
  const av = $('user-avatar');
  if (currentUser.photoUrl && safeUrl(currentUser.photoUrl)) {
    av.innerHTML = `<img src="${safeUrl(currentUser.photoUrl)}" style="width:100%;height:100%;object-fit:cover;border-radius:inherit">`;
  } else {
    av.innerText = currentUser.name.charAt(0).toUpperCase();
  }
  $('user-coins-val').innerText = currentUser.coins || 0;
  const adminBtn = $('admin-nav-btn');
  if (adminBtn) adminBtn.style.display = currentUser.uid === ADMIN_UID ? 'flex' : 'none';

  attachRealTimeLeaderboard();
  attachRealTimeMetrics();
}

function attachRealTimeMetrics() {
  const refreshCounts = () => {
    $('home-sub-count').innerText = cachedSubjectsCount || '0';
    const solved = new Set();
    getHistory().forEach(a => {
      if (a.questionsSnapshot && a.answers) {
        a.questionsSnapshot.forEach((q, i) => {
          if (a.answers[i] === q.ans) solved.add(q.q);
        });
      }
    });
    $('home-q-solved').innerText = `${solved.size} / ${cachedQuestionsCount}`;
  };

  if (metricsListenersAttached) {
    refreshCounts();
    return;
  }
  metricsListenersAttached = true;

  rtdb.ref('subjects').on('value', snap => {
    const data = snap.val() || {};
    cachedSubjectsCount = Object.keys(data).length;
    refreshCounts();
  });

  rtdb.ref('questions').on('value', snap => {
    const data = snap.val() || {};
    cachedQuestionsCount = Object.keys(data).length;
    refreshCounts();
  });
}

/* ===== REAL-TIME LEADERBOARD ===== */
function attachRealTimeLeaderboard() {
  const box = $('real-student-list');
  if (!leaderboardListenerAttached) {
    leaderboardListenerAttached = true;
    box.innerHTML = getCenterLoaderHTML();
    rtdb.ref('results').on('value', snap => {
      const d = snap.val();
      const all = d ? Object.values(d) : [];
      renderLeaderboard(all);
    }, () => {
      const localAll = JSON.parse(localStorage.getItem('harry_global_results') || '[]');
      renderLeaderboard(localAll);
    });
  }
}

function renderLeaderboard(rawList) {
  const box = $('real-student-list');
  const all = (rawList || []).filter(r => r && Number(r.total) > 0 && r.name);
  if (all.length === 0) {
    box.innerHTML = `<div class="empty-state">No toppers recorded yet. Be the first to take a test!</div>`;
    return;
  }

  const map = {};
  all.forEach(r => {
    const score = Number(r.score || 0);
    const total = Number(r.total || 1);
    const pct = total > 0 ? score / total : 0;
    const timeTaken = Number(r.timeTaken || 0);
    const coins = Number(r.coins || 0);
    const key = r.uid
      ? `uid:${r.uid}`
      : (r.deviceId ? `device:${r.deviceId}` : (r.telegramId ? `tg:${r.telegramId}` : `legacy:${String(r.name || '').trim().toLowerCase()}`));

    if (!map[key]) {
      map[key] = {
        ...r,
        score,
        total,
        bestPct: pct,
        bestTime: timeTaken,
        coins,
        attempts: 1,
        history: [r]
      };
    } else {
      const m = map[key];
      m.attempts++;
      m.history.push(r);
      m.coins += coins;
      if (r.photoUrl && !m.photoUrl) m.photoUrl = r.photoUrl;
      if (r.name) m.name = r.name;

      const isBetter =
        pct > m.bestPct ||
        (pct === m.bestPct && score > m.score) ||
        (pct === m.bestPct && score === m.score && timeTaken > 0 && (m.bestTime === 0 || timeTaken < m.bestTime));

      if (isBetter) {
        m.score = score;
        m.total = total;
        m.bestPct = pct;
        m.bestTime = timeTaken;
        m.timeTaken = timeTaken;
        m.testName = r.testName;
      }
    }
  });

  const list = Object.values(map).sort((a, b) => {
    if (b.bestPct !== a.bestPct) return b.bestPct - a.bestPct;
    if (b.score !== a.score) return b.score - a.score;
    if (b.coins !== a.coins) return b.coins - a.coins;
    return (a.bestTime || 999999) - (b.bestTime || 999999);
  });

  box.innerHTML = '';
  list.forEach((item, idx) => {
    const rank = idx + 1;
    const isUser = currentUser && (
      (item.uid && item.uid === currentUser.uid) ||
      (!item.uid && item.deviceId && String(item.deviceId) === String(getDeviceId()))
    );
    let rankClass = 'other', medal = rank, banner = '';
    if (rank === 1) { rankClass = 'top-1'; medal = '🥇'; banner = `<span class="ff-banner gm">⚡ GRANDMASTER TOPPER</span>`; }
    else if (rank === 2) { rankClass = 'top-2'; medal = '🥈'; banner = `<span class="ff-banner heroic">🔥 HEROIC MASTER</span>`; }
    else if (rank === 3) { rankClass = 'top-3'; medal = '🥉'; banner = `<span class="ff-banner diamond">💎 ELITE RANKER</span>`; }

    const row = document.createElement('div');
    row.className = `rank-card ${rankClass} ${isUser ? 'current-user' : ''}`;
    row.onclick = () => openTopperModal(item, rank, banner);
    const timeText = item.timeTaken ? `${Math.floor(item.timeTaken / 60)}m ${item.timeTaken % 60}s` : 'N/A';
    const photo = safeUrl(item.photoUrl);
    const accuracyPct = Math.round((item.bestPct || 0) * 100);
    row.innerHTML = `
      <div class="rank-left">
        <div class="rank-badge">${medal}</div>
        <div class="rank-avatar">${photo ? `<img src="${photo}" alt="Student profile" loading="lazy">` : `<span>${esc(String(item.name || 'T').charAt(0).toUpperCase())}</span>`}</div>
        <div class="rank-details">
          <div class="rank-name">${esc(item.name || 'Student')} ${isUser ? '<span style="color:var(--primary-glow);font-size:10px">(You)</span>' : ''}</div>
          ${banner}
          <div class="rank-meta">🎯 ${accuracyPct}% • ⏱️ ${timeText} • ${item.attempts} Test(s)</div>
        </div>
      </div>
      <div class="rank-right">
        <div class="rank-score">${item.score} / ${item.total}</div>
        <div style="font-size:10px;color:var(--gold);font-weight:700">🪙 ${item.coins || (item.score * 2)} PTS</div>
      </div>`;
    box.appendChild(row);
  });
}

function openTopperModal(t, rank, bannerHtml) {
  const av = $('top-modal-avatar'), photo = safeUrl(t.photoUrl);
  if (photo) av.innerHTML = `<img src="${photo}" alt="Student profile" style="width:100%;height:100%;object-fit:cover;border-radius:inherit;display:block">`;
  else av.innerText = String(t.name || 'T').charAt(0).toUpperCase();
  $('top-modal-name').innerText = t.name || 'Student';
  $('top-modal-banner').innerHTML = bannerHtml || `<span class="ff-banner diamond">RANK #${rank} TOPPER</span>`;
  $('top-modal-bestscore').innerText = `${t.score} / ${t.total}`;
  $('top-modal-coins').innerText = `🪙 ${t.coins || (t.score * 2)} Total PTS Earned`;
  let correct = 0, wrong = 0;
  t.history.forEach(h => { correct += Number(h.score || 0); wrong += Number(h.total || 0) - Number(h.score || 0); });
  $('top-modal-attempts').innerText = t.attempts || 1;
  $('top-modal-correct').innerText = correct;
  $('top-modal-wrong').innerText = wrong;
  const list = $('top-modal-history-list');
  list.innerHTML = '';
  t.history.slice().reverse().forEach(h => {
    const c = document.createElement('div');
    c.className = 'review-card';
    c.style.cssText = 'display:flex;justify-content:space-between;align-items:center';
    c.innerHTML = `<div><div style="font-size:12px;font-weight:800;color:#fff">${esc(h.testName || 'MCQ Test')}</div><div style="font-size:10px;color:var(--text-muted)">${esc(h.date || 'Attempted')}</div></div><div style="font-size:12px;font-weight:800;color:var(--cyan)">${h.score} / ${h.total}</div>`;
    list.appendChild(c);
  });
  $('topper-modal').style.display = 'flex';
}
function closeTopperModal(e) { if (e.target.id === 'topper-modal') $('topper-modal').style.display = 'none'; }

/* ===== SUBJECTS / CHAPTERS / TESTS (100% FREE DIRECT START) ===== */
async function loadselect() {
  switchScreen('subjects-screen');
  const box = $('subjects-list-container');
  box.innerHTML = getCenterLoaderHTML();
  const subjects = await fetchFromDB('subjects');
  if (Object.keys(subjects).length === 0) { box.innerHTML = `<div class="empty-state">No subjects available yet.</div>`; return; }
  box.innerHTML = '';
  const icons = ['📚','🧪','📐','🧮','💻','🌍'];
  Object.keys(subjects).forEach((key, i) => {
    const sub = subjects[key];
    if (!sub) return;
    const card = document.createElement('div');
    card.className = 'selection-card';
    card.onclick = () => loadChapters(key, sub.name || 'Subject');
    card.innerHTML = `<div class="selection-header"><div style="display:flex;align-items:center;gap:12px"><div class="selection-icon-box">${icons[i % icons.length]}</div><div><div class="selection-title">${esc(sub.name || 'Subject')}</div><div class="selection-subtitle">Tap to view Chapters</div></div></div><div style="color:var(--cyan);font-weight:800;font-size:18px">→</div></div>`;
    box.appendChild(card);
  });
}

async function loadChapters(subjectId, subjectName) {
  activeSubjectId = subjectId; activeSubjectName = subjectName;
  switchScreen('Searies-screen');
  $('active-subject-title').innerText = subjectName;
  const box = $('Searies-list-container');
  box.innerHTML = getCenterLoaderHTML();
  const all = await fetchFromDB('Searies');
  const list = Object.keys(all).filter(k => all[k] && all[k].subjectId === subjectId).map(k => ({id: k, ...all[k]}));
  if (list.length === 0) { box.innerHTML = `<div class="empty-state">No Chapters added yet.</div>`; return; }
  box.innerHTML = '';
  list.forEach((chap, idx) => {
    const card = document.createElement('div');
    card.className = 'selection-card';
    card.onclick = () => loadTests(chap.id, chap.name || 'Chapter');
    card.innerHTML = `<div class="selection-header"><div style="display:flex;align-items:center;gap:12px"><div class="selection-icon-box" style="background:rgba(6,182,212,.2)">📖</div><div><div class="selection-title">${esc(chap.name || 'Chapter')}</div><div class="selection-subtitle">Chapter #${idx + 1}</div></div></div><div style="color:var(--cyan);font-weight:800;font-size:18px">→</div></div>`;
    box.appendChild(card);
  });
}

async function loadTests(chapterId, chapterName) {
  activeChapterId = chapterId; activeChapterName = chapterName;
  switchScreen('tests-screen');
  $('active-chapter-title').innerText = chapterName;
  const box = $('tests-list-container');
  box.innerHTML = getCenterLoaderHTML();
  const all = await fetchFromDB('tests');
  const tests = Object.keys(all).filter(k => all[k] && all[k].chapterId === chapterId).map(k => ({id: k, ...all[k]}));
  if (tests.length === 0) { box.innerHTML = `<div class="empty-state">No Tests available yet.</div>`; return; }
  const history = getHistory();
  box.innerHTML = '';
  tests.forEach(test => {
    const recs = history.filter(h => h.testId === test.id || h.testName === test.name);
    const done = recs.length > 0;
    let best = 0, totalQs = 0, wrong = 0, coins = 0;
    if (done) {
      recs.sort((a, b) => b.score - a.score);
      best = recs[0].score; totalQs = recs[0].total; wrong = totalQs - best;
      recs.forEach(r => coins += (r.coins || 0));
    }
    const card = document.createElement('div');
    card.className = `selection-card ${done ? 'test-completed' : ''}`;
    card.onclick = () => prepareTest(test.id, test.name || 'Test');
    card.innerHTML = `
      <div class="selection-header">
        <div style="display:flex;align-items:center;gap:12px">
          <div class="selection-icon-box" style="background:${done ? 'rgba(16,185,129,.25)' : 'rgba(99,102,241,.25)'}">${done ? '🏆' : '📝'}</div>
          <div><div class="selection-title">${esc(test.name || 'MCQ Test')}</div>
          <div class="selection-subtitle">${done ? 'Completed • Tap to Retry Free' : '🆓 Free • Direct Start'}</div></div>
        </div>
        ${done ? '<span class="completed-badge">✓ COMPLETED</span>' : '<span class="free-badge">▶ FREE START</span>'}
      </div>
      ${done ? `<div class="test-stats-strip"><span style="color:var(--emerald)">✓ Best: ${best}/${totalQs}</span><span style="color:var(--rose)">✖ Wrong: ${wrong}</span><span style="color:var(--gold)">🪙 +${coins} PTS</span></div>` : ''}`;
    box.appendChild(card);
  });
}

/* ===== PREPARE / START TEST ===== */
async function prepareTest(testId, testName) {
  activeTestId = testId; activeTestName = testName;
  switchScreen('test-screen');
  $('question-text-box').innerHTML = getCenterLoaderHTML();
  $('options-container').innerHTML = '';
  $('answer-feedback').innerHTML = '';
  $('test-nav-controls').style.display = 'none';
  $('final-submit-btn').style.display = 'none';
  const all = await fetchFromDB('questions');
  currentTestQuestions = Object.keys(all).filter(k => all[k] && all[k].testId === testId).map(k => {
    const d = all[k];
    const ans = {A: 0, B: 1, C: 2, D: 3}[d.correctAnswer] ?? 0;
    return {id: k, q: d.question, opts: [d.optionA, d.optionB, d.optionC, d.optionD], ans};
  });
  if (currentTestQuestions.length === 0) {
    $('question-text-box').innerHTML = `<div class="empty-state">No questions found in this test.</div>`;
    return;
  }
  $('test-nav-controls').style.display = 'flex';
  startTest();
}

function startTest() {
  stopQuestionVoice();
  questionVoiceLastKey = "";
  currentIndex = 0;
  userAnswers = new Array(currentTestQuestions.length).fill(null);
  revealedAnswers = new Array(currentTestQuestions.length).fill(false);
  timeTakenSeconds = 0;
  $('timer-display').innerText = "00:00";
  $('answer-feedback').innerHTML = '';
  renderQuestion(); buildPalette(); startTimer();
}

function requestExitTest() { const m = $('exit-warning-modal'); if (m) m.style.display = 'flex'; }
function closeExitWarning() { const m = $('exit-warning-modal'); if (m) m.style.display = 'none'; }
function confirmExitTest() {
  stopQuestionVoice(); clearInterval(timerInterval); closeExitWarning();
  activeTestId = null; activeTestName = ''; currentTestQuestions = []; userAnswers = []; revealedAnswers = []; timeTakenSeconds = 0;
  switchScreen('tests-screen');
}

function startTimer() {
  clearInterval(timerInterval);
  timerInterval = setInterval(() => {
    timeTakenSeconds++;
    const m = Math.floor(timeTakenSeconds / 60), s = timeTakenSeconds % 60;
    $('timer-display').innerText = `${m < 10 ? '0' : ''}${m}:${s < 10 ? '0' : ''}${s}`;
  }, 1000);
}

/* ===== RENDER QUESTION ===== */
function renderQuestion() {
  const q = currentTestQuestions[currentIndex];
  $('q-indicator').innerText = `Q ${currentIndex + 1} / ${currentTestQuestions.length}`;
  $('badge-num').innerText = `QUESTION ${currentIndex + 1}`;
  $('question-text-box').innerText = q.q;
  if (autoVoiceEnabled) speakCurrentQuestion(false);
  else {
    stopQuestionVoice();
    const note = $('question-voice-note');
    if (note) note.innerText = 'Auto Voice OFF • सुनने के लिए 🔊 दबाएँ';
  }
  $('progress-bar').style.width = `${((currentIndex + 1) / currentTestQuestions.length) * 100}%`;
  const box = $('options-container');
  box.innerHTML = '';
  const revealed = revealedAnswers[currentIndex] === true;
  const sel = userAnswers[currentIndex];
  q.opts.forEach((txt, idx) => {
    if (!txt) return;
    const isSel = sel === idx;
    let cls = '';
    if (revealed) { if (idx === q.ans) cls = 'correct-answer'; if (isSel && idx !== q.ans) cls = 'wrong-answer'; }
    else if (isSel) cls = 'selected';
    const btn = document.createElement('div');
    btn.className = `opt-btn ${cls}`;
    const ind = revealed && idx === q.ans ? '✓' : revealed && isSel && idx !== q.ans ? '✕' : optionLetters[idx];
    btn.innerHTML = `<div class="opt-indicator">${ind}</div><div class="opt-text">${esc(txt)}</div>`;
    if (!revealed) btn.onclick = () => selectOption(idx);
    box.appendChild(btn);
  });
  const fb = $('answer-feedback');
  fb.innerHTML = '';
  if (revealed) {
    const right = `${optionLetters[q.ans]}. ${esc(q.opts[q.ans])}`;
    if (sel === q.ans) fb.innerHTML = `<div class="answer-feedback correct">✅ सही उत्तर!<br>Correct Answer: ${right}</div>`;
    else if (sel === null || sel === undefined) fb.innerHTML = `<div class="answer-feedback wrong">⚪ आपने इस प्रश्न को Skip किया।<br>सही उत्तर: ${right}</div>`;
    else fb.innerHTML = `<div class="answer-feedback wrong">❌ आपका उत्तर गलत है।<br>आपका उत्तर: ${optionLetters[sel]}. ${esc(q.opts[sel])}<br><br>✅ सही उत्तर: ${right}</div>`;
  }
  const submitBtn = $('final-submit-btn'), nextBtn = $('next-question-btn'), prevBtn = $('prev-question-btn');
  if (currentIndex === currentTestQuestions.length - 1) {
    submitBtn.style.display = 'block'; submitBtn.innerText = '✓ FINAL SUBMIT'; nextBtn.style.display = 'none';
  } else {
    submitBtn.style.display = 'none'; nextBtn.style.display = 'flex'; nextBtn.innerText = 'NEXT →';
  }
  prevBtn.style.opacity = currentIndex === 0 ? '0.45' : '1';
}

function selectOption(i) {
  if (revealedAnswers[currentIndex]) return;
  userAnswers[currentIndex] = i;
  revealedAnswers[currentIndex] = true;
  if (i === currentTestQuestions[currentIndex].ans) playCorrectAnswerSound(); else playWrongAnswerSound();
  renderQuestion();
}
function nextQuestion() {
  const sel = userAnswers[currentIndex];
  if (sel === null || sel === undefined) {
    $('answer-feedback').innerHTML = `<div class="answer-feedback wrong">⚠️ पहले इस प्रश्न का उत्तर चुनें।</div>`;
    return;
  }
  if (currentIndex < currentTestQuestions.length - 1) { currentIndex++; renderQuestion(); }
}
function prevQuestion() { if (currentIndex > 0) { currentIndex--; renderQuestion(); } }

/* ===== PALETTE ===== */
function openPalette() { buildPalette(); $('palette-modal').style.display = 'flex'; }
function closePalette(e) { if (e.target.id === 'palette-modal') $('palette-modal').style.display = 'none'; }
function buildPalette() {
  const grid = $('palette-grid-container');
  grid.innerHTML = '';
  currentTestQuestions.forEach((_, idx) => {
    const n = document.createElement('div');
    n.className = `p-node ${userAnswers[idx] !== null ? 'answered' : ''} ${idx === currentIndex ? 'current' : ''}`;
    n.innerText = idx + 1;
    n.onclick = () => { currentIndex = idx; renderQuestion(); $('palette-modal').style.display = 'none'; };
    grid.appendChild(n);
  });
}

/* ===== SOUNDS & COIN ANIMATIONS ===== */
function playAnswerTone(f1, f2, dur = .22) {
  try {
    const A = window.AudioContext || window.webkitAudioContext; if (!A) return;
    const ctx = new A(), now = ctx.currentTime, osc = ctx.createOscillator(), g = ctx.createGain();
    osc.type = 'sine';
    osc.frequency.setValueAtTime(f1, now);
    osc.frequency.exponentialRampToValueAtTime(f2, now + dur);
    g.gain.setValueAtTime(.0001, now);
    g.gain.exponentialRampToValueAtTime(.24, now + .015);
    g.gain.exponentialRampToValueAtTime(.0001, now + dur);
    osc.connect(g); g.connect(ctx.destination);
    osc.start(now); osc.stop(now + dur + .03);
    setTimeout(() => { try { ctx.close(); } catch (e) {} }, 400);
  } catch (e) {}
}
function playCorrectAnswerSound() { playAnswerTone(659.25, 987.77, .16); setTimeout(() => playAnswerTone(783.99, 1174.66, .18), 90); }
function playWrongAnswerSound() { playAnswerTone(392, 246.94, .28); }
function playCoinSound() {
  try {
    const ctx = new (window.AudioContext || window.webkitAudioContext)(), now = ctx.currentTime;
    const osc = ctx.createOscillator(), g = ctx.createGain();
    osc.type = 'sine';
    osc.frequency.setValueAtTime(987.77, now);
    osc.frequency.exponentialRampToValueAtTime(1318.51, now + .08);
    g.gain.setValueAtTime(.3, now);
    g.gain.exponentialRampToValueAtTime(.001, now + .35);
    osc.connect(g); g.connect(ctx.destination);
    osc.start(now); osc.stop(now + .35);
    setTimeout(() => { try { ctx.close(); } catch (e) {} }, 450);
  } catch (e) {}
}

function triggerFlyingCoinsAnimation() {
  const resultChip = $('result-coin-chip');
  const homeChip = $('main-coin-chip');
  const chip = (resultChip && resultChip.offsetParent !== null) ? resultChip : homeChip;
  const rect = chip ? chip.getBoundingClientRect() : { left: window.innerWidth - 90, top: 24, width: 60, height: 24 };
  const targetX = rect.left + (rect.width || 40) / 2 - 12;
  const targetY = rect.top + (rect.height || 24) / 2 - 12;
  const sx = window.innerWidth / 2, sy = window.innerHeight / 2;

  for (let i = 0; i < 12; i++) {
    setTimeout(() => {
      const c = document.createElement('div');
      c.className = 'flying-coin-particle';
      c.innerText = '🪙';
      c.style.left = `${sx + (Math.random() - .5) * 120}px`;
      c.style.top = `${sy + (Math.random() - .5) * 120}px`;
      c.style.opacity = '1';
      document.body.appendChild(c);
      requestAnimationFrame(() => {
        c.style.left = `${targetX}px`;
        c.style.top = `${targetY}px`;
        c.style.transform = 'scale(.45) rotate(360deg)';
        c.style.opacity = '.25';
      });
      setTimeout(() => {
        c.remove();
        if (i === 11 && chip) {
          chip.classList.add('pulse');
          setTimeout(() => chip.classList.remove('pulse'), 450);
        }
      }, 850);
    }, i * 60);
  }
}

function animateNumberCount(el, start, end, prefix = '', suffix = '', dur = 1000) {
  if (!el) return;
  let t0 = null;
  const step = ts => {
    if (!t0) t0 = ts;
    const p = Math.min((ts - t0) / dur, 1);
    el.innerText = `${prefix}${Math.floor(p * (end - start) + start)}${suffix}`;
    if (p < 1) requestAnimationFrame(step);
  };
  requestAnimationFrame(step);
}

/* ===== SUBMIT ===== */
async function submitTest() {
  stopQuestionVoice();
  clearInterval(timerInterval);
  let correct = 0, wrong = 0, skipped = 0;
  userAnswers.forEach((a, i) => {
    if (a === null || a === undefined) skipped++;
    else if (a === currentTestQuestions[i].ans) correct++;
    else wrong++;
  });
  const total = currentTestQuestions.length;
  const accuracy = total > 0 ? Math.round(correct / total * 100) : 0;

  const attemptsMap = getAttemptsMap();
  const attemptNum = (attemptsMap[activeTestId] || 0) + 1;
  attemptsMap[activeTestId] = attemptNum;
  saveAttemptsMap(attemptsMap);

  let earned = 0, bonusMsg = "";
  if (attemptNum > 3) { bonusMsg = " (Max 3 reward attempts reached)"; }
  else {
    const avg = total > 0 ? timeTakenSeconds / total : 999;
    let bonus = 0;
    if (correct > 0 && avg <= 12) { bonus = 10; bonusMsg = " ⚡ Speed Bonus!"; }
    earned = correct * 2 + bonus;
    if (attemptNum > 1) { earned = Math.floor(earned * .5); bonusMsg += " (50% Retry Reward)"; }
  }

  const oldCoins = Number(currentUser.coins || 0);
  currentUser.coins = oldCoins + earned;

  $('result-username-tag').innerText = `STUDENT: ${currentUser.name.toUpperCase()}`;
  $('final-score-text').innerText = `${correct} / ${total}`;
  $('final-accuracy-text').innerText = `Accuracy: ${accuracy}%`;
  $('stat-correct').innerText = correct;
  $('stat-wrong').innerText = wrong;
  $('stat-skipped').innerText = skipped;
  $('result-coins-val').innerText = oldCoins;

  switchScreen('result-screen');

  if (earned > 0) {
    playCoinSound();
    triggerFlyingCoinsAnimation();
    animateNumberCount($('earned-pts-text'), 0, earned, '+', ` PTS Earned!${bonusMsg}`, 1200);
    animateNumberCount($('user-coins-val'), oldCoins, currentUser.coins, '', '', 1200);
    animateNumberCount($('result-coins-val'), oldCoins, currentUser.coins, '', '', 1200);
  } else {
    $('earned-pts-text').innerText = `+0 PTS Earned${bonusMsg}`;
    $('result-coins-val').innerText = currentUser.coins;
  }

  const history = getHistory();
  const resultData = {
    uid: currentUser.uid,
    testId: activeTestId,
    name: currentUser.name,
    email: currentUser.email || '',
    deviceId: getDeviceId(),
    photoUrl: currentUser.photoUrl || '',
    date: new Date().toLocaleString('hi-IN', {timeZone: 'Asia/Kolkata'}),
    score: correct, total, timeTaken: timeTakenSeconds, coins: earned,
    answers: [...userAnswers],
    testName: activeTestName || 'MCQ Test',
    subjectName: activeSubjectName || '',
    questionsSnapshot: currentTestQuestions.map(q => ({q: q.q, opts: q.opts, ans: q.ans})),
    timestamp: Date.now()
  };
  history.unshift(resultData);
  saveHistoryLocal(history);

  try {
    await rtdb.ref('results').push(resultData);
  } catch (e) {
    const localGlobal = JSON.parse(localStorage.getItem('harry_global_results') || '[]');
    localGlobal.unshift(resultData);
    localStorage.setItem('harry_global_results', JSON.stringify(localGlobal));
  }

  await saveUserDataToCloud({
    history: history.slice(0, 100),
    attempts: attemptsMap,
    coins: currentUser.coins,
    lastResultAt: Date.now()
  });
}

/* ===== HISTORY ===== */
function showHistoryList() {
  switchScreen('history-screen');
  const box = $('history-list-container');
  const history = getHistory();
  if (history.length === 0) { box.innerHTML = `<div class="empty-state">You have not completed any tests yet.</div>`; return; }
  box.innerHTML = '';
  history.forEach((a, i) => {
    const card = document.createElement('div');
    card.className = 'rank-card';
    card.innerHTML = `<div class="rank-left"><div class="rank-badge" style="background:rgba(99,102,241,.2);color:var(--primary-glow)">📝</div><div><div class="rank-name">${esc(a.testName || 'Test Attempt')}</div><div style="font-size:10px;color:var(--text-muted);margin-top:2px">${esc(a.date)}</div></div></div><div class="rank-score" style="color:${a.score > a.total / 2 ? 'var(--emerald)' : 'var(--rose)'}">${a.score} / ${a.total}</div>`;
    card.onclick = () => viewHistoryDetail(i);
    box.appendChild(card);
  });
}

function viewHistoryDetail(index) {
  const a = getHistory()[index];
  if (!a) return;
  switchScreen('history-detail-screen');
  $('detail-test-name').innerText = a.testName || 'Comprehensive Test';
  $('detail-date-tag').innerText = a.date;
  $('detail-score-text').innerText = `${a.score} / ${a.total}`;
  const box = $('history-detail-review-container');
  box.innerHTML = '';
  const qs = a.questionsSnapshot || [];
  a.answers.forEach((ans, idx) => {
    const q = qs[idx]; if (!q) return;
    const ok = ans === q.ans;
    let u;
    if (ans === null || ans === undefined) u = `<div style="font-size:11px;color:var(--amber)">⚪ Not Attempted (Skipped)</div>`;
    else u = `<div style="font-size:11px;color:var(${ok ? '--emerald' : '--rose'})">${ok ? '✓' : '✖'} Your Answer: ${optionLetters[ans]}. ${esc(q.opts[ans])}</div>`;
    const card = document.createElement('div');
    card.className = 'review-card';
    card.innerHTML = `<div style="font-size:12px;font-weight:700;color:#fff;margin-bottom:4px">Q${idx + 1}: ${esc(q.q)}</div>${u}${!ok ? `<div style="font-size:11px;color:var(--emerald);margin-top:3px">✓ Correct Answer: ${optionLetters[q.ans]}. ${esc(q.opts[q.ans])}</div>` : ''}`;
    box.appendChild(card);
  });
}

/* ===== NATURAL QUESTION VOICE (/api/tts + Web Speech Fallback) ===== */
function initQuestionVoice() {
  if ('speechSynthesis' in window) {
    const load = () => { questionVoiceVoices = speechSynthesis.getVoices() || []; };
    load();
    if ('onvoiceschanged' in speechSynthesis) speechSynthesis.onvoiceschanged = load;
  }
}

function updateAutoVoiceBtn() {
  const b = $('voice-auto-btn');
  if (!b) return;
  b.classList.toggle('on', autoVoiceEnabled);
  b.innerText = autoVoiceEnabled ? 'Auto: ON' : 'Auto: OFF';
}

function toggleAutoVoice() {
  autoVoiceEnabled = !autoVoiceEnabled;
  localStorage.setItem('hrry_auto_voice', autoVoiceEnabled ? 'true' : 'false');
  updateAutoVoiceBtn();
  if (!autoVoiceEnabled) {
    stopQuestionVoice();
    const n = $('question-voice-note');
    if (n) n.innerText = 'Auto Voice OFF • सुनने के लिए 🔊 दबाएँ';
  } else {
    speakCurrentQuestion(true);
  }
}

function getQuestionVoiceLanguage(text) {
  const v = String(text || '');
  const dev = (v.match(/[\u0900-\u097F]/g) || []).length, lat = (v.match(/[A-Za-z]/g) || []).length;
  return dev > lat * .2 ? 'hi' : 'en';
}

function splitSpeechChunks(text, maxLen = 170) {
  const clean = String(text || '').replace(/\s+/g, ' ').trim();
  if (!clean) return [];
  if (clean.length <= maxLen) return [clean];
  const parts = clean.split(/(?<=[।.?!,;:])\s+/);
  const chunks = [];
  let buf = '';
  for (const p of parts) {
    if ((buf + ' ' + p).trim().length <= maxLen) {
      buf = (buf + ' ' + p).trim();
    } else {
      if (buf) chunks.push(buf);
      if (p.length <= maxLen) {
        buf = p;
      } else {
        const words = p.split(' ');
        let wbuf = '';
        for (const w of words) {
          if ((wbuf + ' ' + w).trim().length <= maxLen) wbuf = (wbuf + ' ' + w).trim();
          else { if (wbuf) chunks.push(wbuf); wbuf = w; }
        }
        buf = wbuf;
      }
    }
  }
  if (buf) chunks.push(buf);
  return chunks;
}

function chooseBestQuestionVoice(langCode) {
  const fullLang = langCode === 'hi' ? 'hi-IN' : 'en-IN';
  const voices = questionVoiceVoices.length ? questionVoiceVoices : (window.speechSynthesis?.getVoices() || []);
  if (!voices.length) return null;
  const m = voices.filter(v => String(v.lang || '').toLowerCase().startsWith(langCode));
  const pool = m.length ? m : voices;
  for (const p of [/natural/i, /neural/i, /google/i, /microsoft/i, /wavenet/i, /enhanced/i]) {
    const hit = pool.find(v => p.test(String(v.name || '')) && (!fullLang || String(v.lang || '').toLowerCase().includes(langCode)));
    if (hit) return hit;
  }
  return pool[0] || null;
}

function stopQuestionVoice() {
  questionVoiceQueueToken++;
  if (questionVoiceTimer) { clearTimeout(questionVoiceTimer); questionVoiceTimer = null; }
  if (questionVoiceAudio) {
    try { questionVoiceAudio.pause(); questionVoiceAudio.src = ''; } catch (e) {}
    questionVoiceAudio = null;
  }
  if ('speechSynthesis' in window) {
    try { speechSynthesis.cancel(); } catch (e) {}
  }
  const b = $('question-voice-btn');
  if (b) b.classList.remove('speaking');
}

function speakWithBrowserFallback(text, langCode, token) {
  if (token !== questionVoiceQueueToken || !('speechSynthesis' in window)) return;
  const btn = $('question-voice-btn'), note = $('question-voice-note');
  const u = new SpeechSynthesisUtterance(text);
  u.lang = langCode === 'hi' ? 'hi-IN' : 'en-IN';
  u.rate = 0.94;
  u.pitch = 1.02;
  const voice = chooseBestQuestionVoice(langCode);
  if (voice) u.voice = voice;
  u.onstart = () => {
    if (token !== questionVoiceQueueToken) return;
    if (btn) btn.classList.add('speaking');
    if (note) note.innerText = '🔊 Natural Voice • Question पढ़ा जा रहा है';
  };
  u.onend = () => {
    if (token !== questionVoiceQueueToken) return;
    if (btn) btn.classList.remove('speaking');
    if (note) note.innerText = 'Natural Voice • फिर सुनने के लिए 🔊 दबाएँ';
  };
  u.onerror = () => {
    if (token !== questionVoiceQueueToken) return;
    if (btn) btn.classList.remove('speaking');
    if (note) note.innerText = '🔊 दबाकर Question सुनें';
  };
  try { speechSynthesis.speak(u); } catch (e) {}
}

function speakCurrentQuestion(force = false) {
  const q = currentTestQuestions[currentIndex];
  if (!q || !q.q) return;
  const text = String(q.q).replace(/[_]+/g, ' dash ').trim();
  if (!text) return;

  const key = `${activeTestId || ''}:${currentIndex}:${text}`;
  if (!force && questionVoiceLastKey === key) return;
  questionVoiceLastKey = key;

  stopQuestionVoice();
  const token = questionVoiceQueueToken;
  const langCode = getQuestionVoiceLanguage(text);
  const chunks = splitSpeechChunks(text, 170);
  const btn = $('question-voice-btn'), note = $('question-voice-note');

  const playChunk = async idx => {
    if (token !== questionVoiceQueueToken) return;
    if (idx >= chunks.length) {
      if (btn) btn.classList.remove('speaking');
      if (note) note.innerText = 'Natural Voice • फिर सुनने के लिए 🔊 दबाएँ';
      return;
    }

    const url = `/api/tts?lang=${encodeURIComponent(langCode)}&text=${encodeURIComponent(chunks[idx])}`;
    const audio = new Audio(url);
    questionVoiceAudio = audio;
    audio.playbackRate = 1.02;

    audio.onplay = () => {
      if (token !== questionVoiceQueueToken) return;
      if (btn) btn.classList.add('speaking');
      if (note) note.innerText = '🔊 Natural Voice • Question पढ़ा जा रहा है';
    };
    audio.onended = () => {
      if (token !== questionVoiceQueueToken) return;
      playChunk(idx + 1);
    };
    audio.onerror = () => {
      if (token !== questionVoiceQueueToken) return;
      speakWithBrowserFallback(chunks.slice(idx).join(' '), langCode, token);
    };

    try {
      await audio.play();
    } catch (err) {
      if (token !== questionVoiceQueueToken) return;
      if (err && err.name === 'NotAllowedError') {
        if (btn) btn.classList.remove('speaking');
        if (note) note.innerText = '🔊 Question सुनने के लिए यहाँ tap करें';
      } else {
        speakWithBrowserFallback(chunks.slice(idx).join(' '), langCode, token);
      }
    }
  };

  questionVoiceTimer = setTimeout(() => playChunk(0), 140);
}
