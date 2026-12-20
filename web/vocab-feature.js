// Mock4U Web — Vocab Booster, Daily 10 Words, Image Upload (DBByte),
// JSON/Single Vocab Quiz Builder, TCS iON Quiz Player, Analysis, Spaced Repetition & Web Push.
import { firebaseConfig, FCM_VAPID_KEY } from './firebase-config.js';

export const EXAM_TAGS = ['SSC', 'CDS', 'NDA', 'Bank', 'Railway'];
export const MAX_VOCAB_IMAGE_BYTES = 5 * 1024 * 1024;
export const VOCAB_JSON_SAMPLE = JSON.stringify({
  title: 'Daily Vocab Quiz #1',
  durationMinutes: 10,
  positiveMarks: 2,
  negativeMarks: 0.5,
  published: true,
  questions: [
    {
      word: 'Abundant',
      textEn: 'Choose the synonym of "Abundant":',
      textHi: '"Abundant" ka samanarthi shabd chunein:',
      optionsEn: ['Scarce', 'Plentiful', 'Tiny', 'Rare'],
      optionsHi: ['Kam', 'Prachur', 'Chhota', 'Durlabh'],
      correctOptionIndex: 1,
      explanationEn: 'Abundant means existing in large quantities (plentiful).',
      explanationHi: 'Abundant ka arth prachur matra mein hona hota hai.'
    }
  ]
}, null, 2);

export function todayDateIso() {
  const d = new Date();
  const y = d.getFullYear();
  const m = String(d.getMonth() + 1).padStart(2, '0');
  const day = String(d.getDate()).padStart(2, '0');
  return `${y}-${m}-${day}`;
}

export function isValidIsoDate(s) {
  return /^\d{4}-\d{2}-\d{2}$/.test(String(s || '').trim());
}

export function formatShortDate(iso) {
  if (!isValidIsoDate(iso)) return iso || 'Undated';
  if (iso === todayDateIso()) return 'Aaj (' + iso.slice(5) + ')';
  const [y, m, d] = iso.split('-').map(Number);
  return new Date(y, m - 1, d).toLocaleDateString('en-IN', { day: 'numeric', month: 'short', year: 'numeric' });
}

const normWord = w => String(w || '').trim().toLowerCase();
const wordMeaningEn = w => String(w?.meaningEn || w?.meaning || '').trim();
const wordMeaningHi = w => String(w?.meaningHi || '').trim();
const wordExampleEn = w => String(w?.exampleEn || w?.example || '').trim();
const wordExampleHi = w => String(w?.exampleHi || '').trim();
const wordImageKey = w => String(w?.objectKey || w?.storagePath || '').trim();
const isFourOpts = a => Array.isArray(a) && a.length === 4 && a.every(x => String(x ?? '').trim().length > 0);
const fmtTimer = s => `${String(Math.floor(Math.max(0, s) / 60)).padStart(2, '0')}:${String(Math.max(0, s) % 60).padStart(2, '0')}`;

function safeArr(v) { return Array.isArray(v) ? v.map(x => String(x ?? '').trim()) : []; }

function resolveCorrectIndex(raw) {
  if (typeof raw === 'number' && Number.isInteger(raw) && raw >= 0 && raw <= 3) return raw;
  const s = String(raw ?? '').trim().toUpperCase();
  if (['0', '1', '2', '3'].includes(s)) return Number(s);
  const map = { A: 0, B: 1, C: 2, D: 3 };
  if (s in map) return map[s];
  return -1;
}

/**
 * Validates and parses a Vocab Quiz JSON payload (either wrapper object or bare question array).
 * Throws a clear Error naming the 1-indexed question number if anything is invalid.
 */
export function parseVocabQuizJson(rawText, fallbackTitle = 'Vocab Quiz') {
  let parsed;
  try {
    parsed = JSON.parse(String(rawText || '').trim());
  } catch (e) {
    throw Error('Invalid JSON syntax: ' + (e.message || 'Check commas, brackets and quotes.'));
  }

  const isArr = Array.isArray(parsed);
  const rawQuestions = isArr ? parsed : parsed?.questions;
  if (!Array.isArray(rawQuestions) || rawQuestions.length === 0) {
    throw Error('Quiz JSON must contain a non-empty "questions" array.');
  }
  if (rawQuestions.length > 100) {
    throw Error('Maximum 100 questions are allowed per vocab quiz.');
  }

  const questions = rawQuestions.map((q, idx) => {
    const qNo = idx + 1;
    if (!q || typeof q !== 'object') {
      throw Error(`Question ${qNo}: must be a JSON object.`);
    }
    const word = String(q.word || '').trim();
    if (!word) {
      throw Error(`Question ${qNo}: missing required "word" field.`);
    }
    const textEn = String(q.textEn || q.questionEn || q.question || q.text || '').trim();
    const textHi = String(q.textHi || q.questionHi || '').trim();
    if (!textEn && !textHi) {
      throw Error(`Question ${qNo} (${word}): missing question text (textEn / textHi / question).`);
    }

    const optsEnRaw = safeArr(q.optionsEn || q.options);
    const optsHiRaw = safeArr(q.optionsHi);
    const hasEn = optsEnRaw.length > 0;
    const hasHi = optsHiRaw.length > 0;

    if (!hasEn && !hasHi) {
      throw Error(`Question ${qNo} (${word}): missing "options" array (exactly 4 options required).`);
    }
    if (hasEn && optsEnRaw.length !== 4) {
      throw Error(`Question ${qNo} (${word}): optionsEn/options must have exactly 4 options (found ${optsEnRaw.length}).`);
    }
    if (hasHi && optsHiRaw.length !== 4) {
      throw Error(`Question ${qNo} (${word}): optionsHi must have exactly 4 options (found ${optsHiRaw.length}).`);
    }
    if (hasEn && optsEnRaw.some(o => !o)) {
      throw Error(`Question ${qNo} (${word}): one or more English options are blank.`);
    }
    if (hasHi && optsHiRaw.some(o => !o)) {
      throw Error(`Question ${qNo} (${word}): one or more Hindi options are blank.`);
    }

    const optionsEn = isFourOpts(optsEnRaw) ? optsEnRaw : optsHiRaw;
    const optionsHi = isFourOpts(optsHiRaw) ? optsHiRaw : optsEnRaw;

    const correctOptionIndex = resolveCorrectIndex(
      q.correctOptionIndex ?? q.correctIndex ?? q.answerIndex ?? q.answer
    );
    if (correctOptionIndex < 0 || correctOptionIndex > 3) {
      throw Error(`Question ${qNo} (${word}): invalid correctOptionIndex (must be 0, 1, 2, 3 or A–D).`);
    }

    const explanationEn = String(q.explanationEn || q.explanation || '').trim();
    const explanationHi = String(q.explanationHi || '').trim();

    return {
      id: String(q.id || `vq_${qNo}`),
      word,
      textEn: textEn || textHi,
      textHi: textHi || textEn,
      optionsEn,
      optionsHi,
      correctOptionIndex,
      explanationEn: explanationEn || explanationHi,
      explanationHi: explanationHi || explanationEn,
      isRevision: false,
    };
  });

  const title = isArr ? fallbackTitle : (String(parsed.title || fallbackTitle).trim() || fallbackTitle);
  const durationMinutes = isArr ? Math.max(5, Math.ceil(questions.length * 0.75)) : Math.max(1, Math.min(180, Number(parsed.durationMinutes) || 10));
  const positiveMarks = isArr ? 2 : (Number(parsed.positiveMarks) > 0 ? Number(parsed.positiveMarks) : 2);
  const negativeMarks = isArr ? 0.5 : (Number(parsed.negativeMarks) >= 0 ? Number(parsed.negativeMarks) : 0.5);
  const publishDate = (!isArr && isValidIsoDate(parsed.publishDate)) ? parsed.publishDate : todayDateIso();
  const published = isArr ? true : parsed.published !== false;

  return { title, durationMinutes, positiveMarks, negativeMarks, publishDate, published, questions };
}

// Track in-flight image URL lookups to avoid duplicate API requests
const inflightImg = new Set();

export function fetchVocabImageUrl(objectKey, ctx) {
  const { state, dbbyteApi, render } = ctx;
  if (!objectKey || state.vocabImgUrls[objectKey] || inflightImg.has(objectKey) || !state.user) return;
  inflightImg.add(objectKey);
  dbbyteApi('/presign-download', { objectKey })
    .then(d => {
      if (d?.url) {
        state.vocabImgUrls[objectKey] = d.url;
        render();
      }
    })
    .catch(e => console.warn('Vocab image fetch error:', e.message))
    .finally(() => inflightImg.delete(objectKey));
}

function getDailyDateGroups(words) {
  const map = new Map();
  for (const w of words) {
    const dt = isValidIsoDate(w.publishDate) ? w.publishDate : '';
    if (!map.has(dt)) map.set(dt, []);
    map.get(dt).push(w);
  }
  const dates = [...map.keys()].filter(Boolean).sort((a, b) => b.localeCompare(a));
  return { map, dates, hasUndated: map.has('') };
}

function getFilteredWords(state) {
  const all = state.vocab || [];
  const { dates } = getDailyDateGroups(all);
  const today = todayDateIso();
  let sel = state.selectedVocabDate;
  if (!sel) {
    if (all.some(w => w.publishDate === today)) sel = today;
    else if (dates.length) sel = dates[0];
    else sel = 'ALL';
  }
  if (sel === 'ALL') return { sel, words: all, dates };
  const list = all.filter(w => w.publishDate === sel);
  return { sel, words: list.length ? list : all, dates };
}

function buildQuestionFromWord(wordObj, pool, idx, isRevision = false) {
  const correctMeaningEn = wordMeaningEn(wordObj) || wordObj.word;
  const correctMeaningHi = wordMeaningHi(wordObj) || correctMeaningEn;
  const others = pool.filter(x => normWord(x.word) !== normWord(wordObj.word));
  const shuffled = [...others].sort(() => Math.random() - 0.5).slice(0, 3);
  const entries = [
    { en: correctMeaningEn, hi: correctMeaningHi, ok: true },
    ...shuffled.map(x => ({
      en: wordMeaningEn(x) || x.word,
      hi: wordMeaningHi(x) || wordMeaningEn(x) || x.word,
      ok: false,
    })),
  ];
  while (entries.length < 4) {
    entries.push({ en: `Option ${entries.length + 1}`, hi: `Vikalp ${entries.length + 1}`, ok: false });
  }
  entries.sort(() => Math.random() - 0.5);
  const correctOptionIndex = entries.findIndex(e => e.ok);
  const exEn = wordExampleEn(wordObj);
  const exHi = wordExampleHi(wordObj);
  return {
    id: `auto_${idx}_${normWord(wordObj.word).replace(/[^a-z0-9]/g, '')}`,
    word: wordObj.word,
    textEn: `Choose the correct meaning of "${wordObj.word}":`,
    textHi: `"${wordObj.word}" ka sahi arth chunein:`,
    optionsEn: entries.map(e => e.en),
    optionsHi: entries.map(e => e.hi),
    correctOptionIndex,
    explanationEn: [correctMeaningEn, exEn ? `Example: ${exEn}` : '', wordObj.trick ? `Trick: ${wordObj.trick}` : ''].filter(Boolean).join(' · '),
    explanationHi: [correctMeaningHi, exHi ? `Udaharan: ${exHi}` : '', wordObj.trick ? `Trick: ${wordObj.trick}` : ''].filter(Boolean).join(' · '),
    isRevision,
  };
}

function findQuestionForWeakWord(wordKey, state) {
  for (const quiz of (state.vocabQuizzes || [])) {
    const q = (quiz.questions || []).find(x => normWord(x.word) === wordKey);
    if (q) return { ...q, id: `rev_${q.id || wordKey}`, isRevision: true };
  }
  const wObj = (state.vocab || []).find(x => normWord(x.word) === wordKey);
  if (wObj && (state.vocab || []).length >= 4) {
    return buildQuestionFromWord(wObj, state.vocab, Date.now() % 10000, true);
  }
  return null;
}

export function clearVocabQuizTimer(state) {
  if (state.vocabQuizTimer) {
    clearInterval(state.vocabQuizTimer);
    state.vocabQuizTimer = null;
  }
}

export function startVocabQuizSession({ quizId, title, questions, durationMinutes, positiveMarks, negativeMarks }, ctx, includeWeak = true) {
  const { state, render, toast } = ctx;
  if (!questions?.length) {
    toast('No questions available for this quiz.');
    return;
  }
  const finalQs = questions.map((q, i) => ({ ...q, id: `${i}_${q.id || 'q'}` }));
  if (includeWeak) {
    const existingWords = new Set(finalQs.map(q => normWord(q.word)));
    const weakList = (state.profile?.weakVocabWords || []).map(normWord).filter(Boolean);
    for (const wk of weakList) {
      if (existingWords.has(wk)) continue;
      const revQ = findQuestionForWeakWord(wk, state);
      if (revQ) {
        finalQs.push({ ...revQ, id: `rev_${finalQs.length}_${revQ.id}` });
        existingWords.add(wk);
      }
      if (finalQs.length >= 40) break;
    }
  }
  const mins = Math.max(1, Number(durationMinutes) || Math.ceil(finalQs.length * 0.75));
  clearVocabQuizTimer(state);
  state.activeVocabQuiz = {
    quizId: quizId || 'auto',
    title: title || 'Vocab Quiz',
    questions: finalQs,
    durationMinutes: mins,
    positiveMarks: Number(positiveMarks) > 0 ? Number(positiveMarks) : 2,
    negativeMarks: Number(negativeMarks) >= 0 ? Number(negativeMarks) : 0.5,
    lang: state.profile?.preferredLanguage === 'HINDI' ? 'HINDI' : 'ENGLISH',
    index: 0,
    answers: {},
    marked: {},
    visited: { [finalQs[0].id]: 1 },
    secondsLeft: mins * 60,
    startedAt: Date.now(),
  };
  state.vocabQuizResult = null;
  state.vocabQuizTimer = setInterval(() => {
    const sess = state.activeVocabQuiz;
    if (!sess) { clearVocabQuizTimer(state); return; }
    sess.secondsLeft--;
    const el = document.getElementById('vq-timer');
    if (el) el.textContent = fmtTimer(sess.secondsLeft);
    if (sess.secondsLeft <= 0) {
      clearVocabQuizTimer(state);
      submitVocabQuiz(true, ctx);
    }
  }, 1000);
  render();
  window.scrollTo(0, 0);
}

function vqStatus(sess, q) {
  const a = sess.answers[q.id] !== undefined;
  const m = !!sess.marked[q.id];
  if (a && m) return 'ansmark';
  if (m) return 'mark';
  if (a) return 'ans';
  if (sess.visited[q.id]) return 'noans';
  return 'nv';
}

export async function submitVocabQuiz(auto, ctx) {
  const { state, fs, toast, render, refresh } = ctx;
  const sess = state.activeVocabQuiz;
  if (!sess) return;
  clearVocabQuizTimer(state);

  const P = Number(sess.positiveMarks || 2);
  const N = Number(sess.negativeMarks || 0.5);
  let correct = 0, wrong = 0;
  const wrongWordsSet = new Set();
  const correctedWordsSet = new Set();

  for (const q of sess.questions) {
    const ans = sess.answers[q.id];
    const wk = normWord(q.word);
    if (ans === undefined) continue;
    if (Number(ans) === Number(q.correctOptionIndex)) {
      correct++;
      if (wk) correctedWordsSet.add(wk);
    } else {
      wrong++;
      if (wk) wrongWordsSet.add(wk);
    }
  }

  const totalQ = sess.questions.length;
  const attempted = correct + wrong;
  const unattempted = totalQ - attempted;
  const totalMarks = totalQ * P;
  const score = correct * P - wrong * N;
  const accuracyPercent = attempted ? (correct / attempted) * 100 : 0;
  const attemptPercent = totalQ ? (attempted / totalQ) * 100 : 0;
  const timeSpentSeconds = Math.max(0, Math.round((Date.now() - sess.startedAt) / 1000));

  // Spaced repetition update: keep wrong words, remove mastered words
  const prevWeak = new Set((state.profile?.weakVocabWords || []).map(normWord).filter(Boolean));
  for (const w of correctedWordsSet) prevWeak.delete(w);
  for (const w of wrongWordsSet) prevWeak.add(w);
  const updatedWeak = [...prevWeak].slice(0, 200);
  if (state.profile) state.profile.weakVocabWords = updatedWeak;

  const wrongWordsDisplay = [...new Set(
    sess.questions
      .filter(q => {
        const a = sess.answers[q.id];
        return a !== undefined && Number(a) !== Number(q.correctOptionIndex);
      })
      .map(q => q.word)
      .filter(Boolean)
  )];

  const rec = {
    quizId: sess.quizId,
    quizTitle: sess.title,
    studentId: state.user.uid,
    studentName: state.profile?.fullName || state.user?.displayName || 'Student',
    studentEmail: state.user?.email || '',
    responses: sess.answers,
    questions: sess.questions,
    score,
    totalMarks,
    positiveMarks: P,
    negativeMarks: N,
    correctCount: correct,
    incorrectCount: wrong,
    unattemptedCount: unattempted,
    attemptedCount: attempted,
    accuracyPercent,
    attemptPercent,
    timeSpentSeconds,
    wrongWords: wrongWordsDisplay,
    language: sess.lang,
    auto,
  };

  let cmp = null;
  if (state.user?.uid) {
    try {
      await fs.addDoc(fs.collection(fs.db, 'vocabAttempts'), {
        quizId: rec.quizId,
        quizTitle: rec.quizTitle,
        studentId: rec.studentId,
        studentName: rec.studentName,
        score,
        totalMarks,
        correctCount: correct,
        incorrectCount: wrong,
        unattemptedCount: unattempted,
        attemptedCount: attempted,
        accuracyPercent,
        attemptPercent,
        timeSpentSeconds,
        wrongWords: wrongWordsDisplay,
        language: rec.language,
        submittedAt: fs.serverTimestamp(),
      });
    } catch (e) { console.warn('Could not save vocabAttempt:', e); }

    try {
      await fs.updateDoc(fs.doc(fs.db, 'users', state.user.uid), {
        weakVocabWords: updatedWeak,
        updatedAt: fs.serverTimestamp(),
      });
    } catch (e) { console.warn('Could not update weakVocabWords:', e); }

    if (rec.quizId && rec.quizId !== 'retry_weak') {
      try {
        await fs.setDoc(fs.doc(fs.db, 'vocabScores', `${rec.quizId}_${state.user.uid}`), {
          quizId: rec.quizId,
          studentId: state.user.uid,
          score,
          totalMarks,
          submittedAt: fs.serverTimestamp(),
        });
        const sn = await fs.getDocs(fs.query(fs.collection(fs.db, 'vocabScores'), fs.where('quizId', '==', rec.quizId)));
        const all = sn.docs.map(d => d.data());
        const me = all.find(x => x.studentId === state.user.uid);
        if (me && all.length >= 2) {
          const sv = Number(me.score);
          const below = all.filter(x => Number(x.score) < sv).length;
          const eq = all.filter(x => Number(x.score) === sv).length;
          const above = all.filter(x => Number(x.score) > sv).length;
          cmp = {
            avg: all.reduce((s, y) => s + Number(y.score), 0) / all.length,
            top: Math.max(...all.map(y => Number(y.score))),
            total: all.length,
            pct: ((below + 0.5 * eq) / all.length) * 100,
            rank: above + 1,
          };
        }
      } catch (e) { console.warn('vocabScores comparison failed:', e); }
    }
  }

  state.vocabQuizResult = { ...rec, cmp };
  state.vocabAttempts = [{ ...rec, id: 'local-' + Date.now(), submittedAt: new Date() }, ...(state.vocabAttempts || [])];
  state.activeVocabQuiz = null;
  render();
  toast(auto ? 'Time is up! Vocab Quiz submitted.' : 'Vocab Quiz submitted!');
  refresh().catch(() => {});
}

// ---------- Web Push Notifications ----------
export function countRegisteredDevices(state) {
  const tokens = new Set();
  for (const u of (state.allUsers || [])) {
    if (Array.isArray(u.fcmTokens)) {
      for (const t of u.fcmTokens) if (t) tokens.add(String(t));
    }
  }
  return tokens;
}

export async function removeDeadTokensFromUsers(deadTokens, ctx) {
  if (!deadTokens?.length) return;
  const deadSet = new Set(deadTokens);
  const { state, fs } = ctx;
  for (const u of (state.allUsers || [])) {
    if (!Array.isArray(u.fcmTokens)) continue;
    const stale = u.fcmTokens.filter(t => deadSet.has(t));
    if (stale.length) {
      try {
        await fs.updateDoc(fs.doc(fs.db, 'users', u.id), { fcmTokens: fs.arrayRemove(...stale) });
      } catch (e) { console.warn('Could not clean dead token for user', u.id, e); }
    }
  }
}

export async function sendPushBroadcast({ title, message, link }, ctx) {
  const { state, dbbyteApi } = ctx;
  const tokens = [...countRegisteredDevices(state)];
  if (!tokens.length) return { sent: 0, failed: 0, deadTokens: [], noTokens: true };
  const res = await dbbyteApi('/send-push', { title, message, link: link || '', tokens });
  if (Array.isArray(res.deadTokens) && res.deadTokens.length) {
    await removeDeadTokensFromUsers(res.deadTokens, ctx);
  }
  return res;
}

async function getBrowserFcmToken() {
  if (!('serviceWorker' in navigator) || !('Notification' in window) || !('PushManager' in window)) {
    throw Error('Is browser mein Web Push support nahi hai. Android Chrome use karein.');
  }
  if (!FCM_VAPID_KEY) {
    throw Error('Web Push VAPID key missing hai. Firebase Console -> Cloud Messaging -> Web Push certificates se key lekar web/firebase-config.js mein FCM_VAPID_KEY set karein.');
  }
  const { initializeApp, getApps } = await import('https://www.gstatic.com/firebasejs/11.10.0/firebase-app.js');
  const { getMessaging, getToken, isSupported } = await import('https://www.gstatic.com/firebasejs/11.10.0/firebase-messaging.js');
  const ok = await isSupported().catch(() => false);
  if (!ok) throw Error('Firebase Messaging is browser/context mein supported nahi hai (HTTPS required).');
  const fbApp = getApps().length ? getApps()[0] : initializeApp(firebaseConfig);
  const messaging = getMessaging(fbApp);
  const reg = await navigator.serviceWorker.register('./firebase-messaging-sw.js');
  await navigator.serviceWorker.ready;
  const token = await getToken(messaging, { vapidKey: FCM_VAPID_KEY, serviceWorkerRegistration: reg });
  if (!token) throw Error('Push token generate nahi hua. Notification permission check karein.');
  return token;
}

export async function saveFcmTokenForUser(token, ctx) {
  const { state, fs } = ctx;
  if (!state.user?.uid || !token) return;
  try {
    await fs.updateDoc(fs.doc(fs.db, 'users', state.user.uid), {
      fcmTokens: fs.arrayUnion(token),
      updatedAt: fs.serverTimestamp(),
    });
    const list = Array.isArray(state.profile?.fcmTokens) ? [...state.profile.fcmTokens] : [];
    if (!list.includes(token)) list.push(token);
    if (state.profile) state.profile.fcmTokens = list;
  } catch (e) { console.warn('Could not save FCM token:', e); }
}

export async function initWebPushIfGranted(ctx) {
  if (!ctx.state.user?.uid) return;
  if (!('Notification' in window) || Notification.permission !== 'granted') return;
  if (!FCM_VAPID_KEY) return;
  try {
    const token = await getBrowserFcmToken();
    await saveFcmTokenForUser(token, ctx);
  } catch (e) { console.warn('Push refresh skipped:', e.message); }
}

export async function requestWebPushPermission(ctx) {
  const { toast, render } = ctx;
  try {
    if (!('Notification' in window)) throw Error('Notifications is browser mein supported nahi hain.');
    const perm = await Notification.requestPermission();
    if (perm !== 'granted') {
      toast('Notification permission deny kar di gayi. Browser settings se baad mein ON kar sakte hain.');
      render();
      return;
    }
    const token = await getBrowserFcmToken();
    await saveFcmTokenForUser(token, ctx);
    toast('Notifications ON ho gayi! Ab sab updates seedhe phone par milenge.');
    render();
  } catch (e) {
    toast(e.message || 'Notifications enable nahi ho payi.');
    render();
  }
}

export function renderPushPromptBanner(ctx) {
  const { state } = ctx;
  if (!('Notification' in window) || !state.user) return '';
  if (state.pushPromptDismissed) return '';
  if (Notification.permission !== 'default') return '';
  return `<section class="push-prompt-card" role="region" aria-label="Notification alert prompt">
    <div>
      <h4>🔔 Updates seedhe apne phone par paayein!</h4>
      <p>Naye <b>Mock Tests</b>, <b>Daily 10 Words</b> aur <b>Current Affairs PDF</b> aate hi turant alert paane ke liye notifications allow karein. Jab chahein band kar sakte hain.</p>
    </div>
    <div class="push-prompt-actions">
      <button class="btn" data-action="enable-push">Allow Notifications</button>
      <button class="btn ghost" data-action="dismiss-push">Baad mein</button>
    </div>
  </section>`;
}

// ---------- Student Views ----------
export function renderVocabView(ctx) {
  const { state, esc, dateText } = ctx;
  const allWords = state.vocab || [];
  const { sel, words, dates } = getFilteredWords(state);
  const weakList = (state.profile?.weakVocabWords || []).filter(Boolean);
  const quizzes = (state.vocabQuizzes || []).filter(q => q.published !== false || ctx.isAdmin());
  const attempts = (state.vocabAttempts || []).slice(0, 15);
  const today = todayDateIso();

  const dateChips = [
    ...(dates.map(d => `<button class="vocab-chip ${sel === d ? 'active' : ''}" data-action="vocab-date" data-date="${esc(d)}">${d === today ? '🔥 Aaj ke 10 Word' : esc(formatShortDate(d))}</button>`)),
    `<button class="vocab-chip ${sel === 'ALL' ? 'active' : ''}" data-action="vocab-date" data-date="ALL">All (${allWords.length})</button>`,
  ].join('');

  let cardHtml = '';
  if (!words.length) {
    cardHtml = `<div class="empty">Vocabulary words will appear here once published by the Admin.</div>`;
  } else {
    const idx = Math.max(0, Math.min(state.vocabIndex || 0, words.length - 1));
    const w = words[idx];
    const key = wordImageKey(w);
    if (key) fetchVocabImageUrl(key, ctx);
    const imgUrl = key ? state.vocabImgUrls[key] : '';
    const mEn = wordMeaningEn(w);
    const mHi = wordMeaningHi(w);
    const exEn = wordExampleEn(w);
    const exHi = wordExampleHi(w);
    const tags = Array.isArray(w.examTags) ? w.examTags : [];

    cardHtml = `<section class="card vocab-card">
      <div class="row">
        <span class="pill">WORD ${idx + 1} OF ${words.length}</span>
        ${w.publishDate === today ? `<span class="vocab-tag date">🔥 Aaj ke Word</span>` : w.publishDate ? `<span class="vocab-tag date">${esc(formatShortDate(w.publishDate))}</span>` : ''}
      </div>
      <div class="vocab-img-box">
        ${imgUrl ? `<img class="vocab-img" src="${esc(imgUrl)}" alt="${esc(w.word)}">` : key ? `<div class="vocab-img-loading">Loading image…</div>` : `<div class="vocab-emoji" style="margin:12px auto">${esc(w.emoji || '📘')}</div>`}
      </div>
      <h2 class="vocab-word-title">${esc(w.word)}</h2>
      ${tags.length ? `<div class="vocab-tags">${tags.map(t => `<span class="vocab-tag">${esc(t)}</span>`).join('')}</div>` : ''}
      <div class="vocab-meta-box">
        <small>Meaning (Arth)</small>
        ${mEn ? `<p><b>EN:</b> ${esc(mEn)}</p>` : ''}
        ${mHi ? `<p class="hi"><b>HI:</b> ${esc(mHi)}</p>` : ''}
      </div>
      ${(exEn || exHi) ? `<div class="vocab-meta-box">
        <small>Example Sentence</small>
        ${exEn ? `<p>${esc(exEn)}</p>` : ''}
        ${exHi ? `<p class="hi">${esc(exHi)}</p>` : ''}
      </div>` : ''}
      ${(w.synonym || w.antonym) ? `<div class="vocab-synant">
        <div class="vocab-meta-box" style="margin:0"><small>Synonym</small><p>${esc(w.synonym || '—')}</p></div>
        <div class="vocab-meta-box" style="margin:0"><small>Antonym</small><p>${esc(w.antonym || '—')}</p></div>
      </div>` : ''}
      ${w.trick ? `<div class="vocab-trick"><b>💡 Yaad rakhne ki trick</b>${esc(w.trick)}</div>` : ''}
      <div class="vocab-word-dots">${words.map((_, i) => `<button class="vocab-dot ${i === idx ? 'active' : ''}" data-action="vocab-jump" data-index="${i}">${i + 1}</button>`).join('')}</div>
      <div class="row">
        <button class="btn secondary" data-action="vocab-prev" ${idx === 0 ? 'disabled' : ''}>← Previous</button>
        <button class="btn" data-action="vocab-next">${idx === words.length - 1 ? (allWords.length >= 4 ? 'Take Auto Quiz →' : 'Done') : 'Next Word →'}</button>
      </div>
    </section>`;
  }

  const weakHtml = weakList.length ? `<section class="vocab-weak-card">
    <div class="row" style="flex-wrap:wrap">
      <div>
        <h3>⚠️ Weak Words (${weakList.length})</h3>
        <p>Ye words pichle quiz mein galat hue the. Next quiz mein ye automatically wapas aayenge jab tak sahi na ho jaayein.</p>
      </div>
      <button class="btn danger" data-action="vocab-retry-weak">Retry Wrong Words →</button>
    </div>
    <div class="vocab-tags" style="justify-content:flex-start;margin-top:10px;margin-bottom:0">${weakList.slice(0, 20).map(w => `<span class="vocab-tag weak">${esc(w)}</span>`).join('')}</div>
  </section>` : '';

  const quizHtml = `<div class="section-head"><h3>📝 Vocab Quizzes</h3><button class="btn secondary" data-action="vocab-start-auto" ${allWords.length < 4 ? 'disabled' : ''}>⚡ Auto Quiz (${Math.min(10, allWords.length)} Q)</button></div>
    ${quizzes.length ? `<div class="vocab-quiz-grid">${quizzes.map(q => `<article class="card">
      <div class="row"><span class="pill">TCS iON · ${q.questions?.length || 0} Q</span><small class="muted">${esc(q.publishDate || '')}</small></div>
      <h3>${esc(q.title)}</h3>
      <div class="meta"><span>⏱️ ${q.durationMinutes || 10} min</span><span>+${q.positiveMarks ?? 2} / −${q.negativeMarks ?? 0.5}</span></div>
      <button class="btn full" data-action="vocab-start-quiz" data-id="${esc(q.id)}">▶️ Start Vocab Quiz</button>
    </article>`).join('')}</div>` : `<div class="empty">Admin abhi custom quiz add kar rahe hain. Tab tak upar <b>Auto Quiz</b> se practice karein!</div>`}`;

  const historyHtml = attempts.length ? `<div class="section-head"><h3>📈 Score History</h3></div>
    <div class="table-wrap"><table class="table"><thead><tr><th>Quiz</th><th>Score</th><th>Accuracy</th><th>Wrong Words</th><th>Date</th></tr></thead><tbody>
      ${attempts.map(a => `<tr><td>${esc(a.quizTitle || 'Vocab Quiz')}</td><td>${Number(a.score || 0).toFixed(2)} / ${Number(a.totalMarks || 0).toFixed(2)}</td><td>${Number(a.accuracyPercent || 0).toFixed(1)}%</td><td>${Array.isArray(a.wrongWords) ? a.wrongWords.length : 0}</td><td>${dateText(a.submittedAt)}</td></tr>`).join('')}
    </tbody></table></div>` : '';

  return `<div class="vocab-wrap">
    ${renderPushPromptBanner(ctx)}
    <div class="section-head" style="margin-top:0"><h3>🔥 Daily 10 Words</h3><span class="pill">${words.length} shown</span></div>
    ${allWords.length ? `<div class="vocab-date-chips">${dateChips}</div>` : ''}
    ${cardHtml}
    ${weakHtml}
    ${quizHtml}
    ${historyHtml}
  </div>`;
}

export function renderVocabQuizPlayer(ctx) {
  const { state, esc } = ctx;
  const sess = state.activeVocabQuiz;
  if (!sess) return '';
  const qs = sess.questions || [];
  const q = qs[sess.index];
  if (!q) return '';
  sess.visited[q.id] = 1;
  const hi = sess.lang === 'HINDI';
  const text = hi ? (q.textHi || q.textEn) : (q.textEn || q.textHi);
  const opts = hi ? (isFourOpts(q.optionsHi) ? q.optionsHi : q.optionsEn) : (isFourOpts(q.optionsEn) ? q.optionsEn : q.optionsHi);
  const ch = sess.answers[q.id];
  const nm = state.profile?.fullName || state.user?.displayName || 'Candidate';
  const cnt = k => qs.filter(x => vqStatus(sess, x) === k).length;

  return `<div class="exam pat-TCS">
    <header class="exh">
      <div><b>TCS iON · Vocab Quiz</b><small>${esc(sess.title)}</small></div>
      <div class="cand"><span class="av">${esc(nm[0] || 'C')}</span><div><b>${esc(nm)}</b><small>Candidate</small></div></div>
    </header>
    <div class="tbody">
      <div class="mainq">
        <div class="row" style="margin-bottom:12px;flex-wrap:wrap">
          <span class="pill">Question ${sess.index + 1} / ${qs.length}</span>
          <div class="row">
            <button class="btn secondary" data-action="vq-toggle-lang">${hi ? 'English' : 'हिन्दी'}</button>
            <span class="timer" id="vq-timer">${fmtTimer(sess.secondsLeft)}</span>
          </div>
        </div>
        <section class="card question">
          <div class="row" style="flex-wrap:wrap">
            <span class="vq-word-pill">📘 ${esc(q.word)} ${q.isRevision ? '· 🔁 Revision' : ''}</span>
            <span class="muted" style="font-size:11px">+${sess.positiveMarks} / −${sess.negativeMarks}</span>
          </div>
          <h3>${esc(text)}</h3>
          ${opts.map((o, i) => `<label class="option ${ch === i ? 'selected' : ''}">
            <input type="radio" name="vq_answer" value="${i}" ${ch === i ? 'checked' : ''}>
            <span>${String.fromCharCode(65 + i)}.</span>
            <span>${esc(o)}</span>
          </label>`).join('')}
          <div class="tabs" style="margin-top:20px">
            <button class="btn" data-action="vq-save-next">Save &amp; Next</button>
            <button class="btn secondary" data-action="vq-mark-next">Mark for Review &amp; Next</button>
            <button class="btn secondary" data-action="vq-clear">Clear Response</button>
            <button class="btn ghost" data-action="vq-prev" ${sess.index === 0 ? 'disabled' : ''}>← Previous</button>
            <button class="btn danger" data-action="vq-submit">Submit Test</button>
          </div>
        </section>
      </div>
      <aside class="side">
        <div class="section-head" style="margin-top:0"><h3>Question Palette</h3></div>
        <div class="legend">
          <span class="s-ans">Answered ${cnt('ans')}</span>
          <span class="s-noans">Not Answered ${cnt('noans')}</span>
          <span class="s-mark">Marked ${cnt('mark') + cnt('ansmark')}</span>
          <span class="s-nv">Not Visited ${cnt('nv')}</span>
        </div>
        <div class="palette">
          ${qs.map((x, i) => `<button class="pal s-${vqStatus(sess, x)} ${i === sess.index ? 'cur' : ''}" data-action="vq-go" data-index="${i}">${i + 1}</button>`).join('')}
        </div>
      </aside>
    </div>
  </div>`;
}

export function renderVocabQuizResult(ctx) {
  const { state, esc } = ctx;
  const r = state.vocabQuizResult;
  if (!r) return '';
  const hi = r.language === 'HINDI';
  const stat = (label, val) => `<div class="stat"><span>${label}</span><strong>${val}</strong></div>`;
  const cmp = r.cmp;

  const qCards = (r.questions || []).map((q, i) => {
    const a = r.responses[q.id];
    const isOk = a !== undefined && Number(a) === Number(q.correctOptionIndex);
    const isSkip = a === undefined;
    const border = isSkip ? '#6B6693' : isOk ? '#15803D' : '#B91C1C';
    const opts = hi ? (isFourOpts(q.optionsHi) ? q.optionsHi : q.optionsEn) : (isFourOpts(q.optionsEn) ? q.optionsEn : q.optionsHi);
    const qText = hi ? (q.textHi || q.textEn) : (q.textEn || q.textHi);
    return `<article class="qa" style="border-left-color:${border}">
      <div class="row" style="flex-wrap:wrap">
        <span class="pill">Q${i + 1} · ${esc(q.word)}</span>
        <span class="${isSkip ? 'muted' : isOk ? 'qa-ok' : 'qa-bad'}" style="font-size:12px">${isSkip ? 'Unattempted' : isOk ? '✅ Correct' : '❌ Wrong'}</span>
      </div>
      <h4>${esc(qText)}</h4>
      <p class="qa-opt-line">Your answer: <b class="${isSkip ? '' : isOk ? 'qa-ok' : 'qa-bad'}">${isSkip ? 'Not attempted' : esc(opts[a] || '')}</b></p>
      <p class="qa-opt-line">Correct answer: <b class="qa-ok">${esc(opts[q.correctOptionIndex] || '')}</b></p>
      ${q.explanationEn ? `<p class="muted" style="margin:6px 0 2px"><b>EN:</b> ${esc(q.explanationEn)}</p>` : ''}
      ${q.explanationHi && q.explanationHi !== q.explanationEn ? `<p class="muted" style="margin:2px 0"><b>HI:</b> ${esc(q.explanationHi)}</p>` : ''}
    </article>`;
  }).join('');

  return `<div class="vocab-wrap">
    <section class="hero">
      <div class="row" style="flex-wrap:wrap">
        <div>
          <span class="pill">VOCAB QUIZ ANALYSIS ${r.auto ? '· AUTO-SUBMITTED' : ''}</span>
          <h3>${esc(r.quizTitle)}</h3>
          <div class="big">${r.score.toFixed(2)} <small>/ ${r.totalMarks.toFixed(2)}</small></div>
        </div>
        <button class="btn secondary" data-action="vq-close-result">← Back to Vocab Booster</button>
      </div>
    </section>
    <div class="grid stats9">
      ${stat('Total Marks', r.totalMarks.toFixed(2))}
      ${stat('Marks Obtained', r.score.toFixed(2))}
      ${stat('Correct', `<span class="qa-ok">${r.correctCount}</span>`)}
      ${stat('Wrong', `<span class="qa-bad">${r.incorrectCount}</span>`)}
      ${stat('Unattempted', r.unattemptedCount)}
      ${stat('Accuracy %', r.accuracyPercent.toFixed(1) + '%')}
      ${stat('Attempt %', r.attemptPercent.toFixed(1) + '%')}
      ${stat('Time Taken', fmtTimer(r.timeSpentSeconds))}
      ${stat('Rank / %ile', cmp ? `#${cmp.rank} (${cmp.pct.toFixed(0)}%)` : 'Waiting')}
    </div>
    ${r.wrongWords?.length ? `<section class="vocab-weak-card">
      <div class="row" style="flex-wrap:wrap">
        <div>
          <h3>⚠️ Weak Words (${r.wrongWords.length})</h3>
          <p>Ye words save ho gaye hain aur next vocab quiz mein automatically aayenge.</p>
        </div>
        <button class="btn danger" data-action="vocab-retry-result-weak">Retry Wrong Words →</button>
      </div>
      <div class="vocab-tags" style="justify-content:flex-start;margin-top:10px;margin-bottom:0">${r.wrongWords.map(w => `<span class="vocab-tag weak">${esc(w)}</span>`).join('')}</div>
    </section>` : ''}
    <div class="section-head"><h3>🔍 Question-by-Question Analysis</h3></div>
    ${qCards}
    <button class="btn full" data-action="vq-close-result">Back to Vocab Booster</button>
  </div>`;
}

// ---------- Admin Views ----------
export function renderAdminVocabSection(ctx) {
  const { state, esc } = ctx;
  const editing = state.editingVocabId ? (state.vocab || []).find(w => w.id === state.editingVocabId) : null;
  const selectedTags = editing && Array.isArray(editing.examTags) ? editing.examTags : [];
  const existKey = editing ? wordImageKey(editing) : '';
  if (existKey) fetchVocabImageUrl(existKey, ctx);
  const existImg = existKey ? state.vocabImgUrls[existKey] : '';

  const wordRows = (state.vocab || []).map(w => {
    const k = wordImageKey(w);
    if (k) fetchVocabImageUrl(k, ctx);
    const img = k ? state.vocabImgUrls[k] : '';
    const tags = Array.isArray(w.examTags) && w.examTags.length ? w.examTags.join(', ') : '';
    return `<div class="vocab-admin-item">
      ${img ? `<img class="vocab-thumb" src="${esc(img)}" alt="${esc(w.word)}">` : `<div class="vocab-thumb-emoji">${esc(w.emoji || '📘')}</div>`}
      <div class="grow">
        <b>${esc(w.word)} ${w.publishDate ? `<span class="vocab-tag date" style="margin-left:6px">${esc(w.publishDate)}</span>` : ''}</b>
        <small>${esc(wordMeaningEn(w))}${wordMeaningHi(w) ? ' · ' + esc(wordMeaningHi(w)) : ''}</small>
        ${tags ? `<small style="color:#4930C8">Tags: ${esc(tags)}</small>` : ''}
      </div>
      <div class="vocab-admin-actions">
        <button class="btn secondary" data-action="edit-vocab" data-id="${esc(w.id)}">Edit</button>
        <button class="btn danger" data-action="delete-vocab" data-id="${esc(w.id)}">Delete</button>
      </div>
    </div>`;
  }).join('');

  const quizRows = (state.vocabQuizzes || []).map(q => `<div class="vocab-admin-item">
    <div class="vocab-thumb-emoji">📝</div>
    <div class="grow">
      <b>${esc(q.title)}</b>
      <small>${q.questions?.length || 0} Q · ${q.durationMinutes || 10} min · +${q.positiveMarks ?? 2}/−${q.negativeMarks ?? 0.5} · ${esc(q.publishDate || '')}</small>
    </div>
    <div class="vocab-admin-actions">
      <button class="btn danger" data-action="delete-vocab-quiz" data-id="${esc(q.id)}">Delete</button>
    </div>
  </div>`).join('');

  return `<section class="card" style="grid-column:1 / -1">
    <div class="row" style="flex-wrap:wrap">
      <h3>🔤 ${editing ? `Edit Word: ${esc(editing.word)}` : 'Add Vocabulary Word (Daily 10 + Image)'}</h3>
      ${editing ? `<button class="btn ghost" data-action="cancel-edit-vocab">Cancel Edit</button>` : ''}
    </div>
    <div class="form-grid">
      <div class="field"><label>Word *</label><input id="vocab-word" maxlength="80" value="${esc(editing?.word || '')}"></div>
      <div class="field"><label>Publish Date (Daily 10 Words)</label><input id="vocab-date" type="date" value="${esc(editing?.publishDate || todayDateIso())}"></div>
      <div class="field"><label>Meaning (English) *</label><input id="vocab-meaning-en" maxlength="300" value="${esc(wordMeaningEn(editing))}"></div>
      <div class="field"><label>Meaning (Hindi)</label><input id="vocab-meaning-hi" maxlength="300" value="${esc(wordMeaningHi(editing))}"></div>
      <div class="field"><label>Example Sentence (English) *</label><textarea id="vocab-example-en" maxlength="600">${esc(wordExampleEn(editing))}</textarea></div>
      <div class="field"><label>Example Sentence (Hindi)</label><textarea id="vocab-example-hi" maxlength="600">${esc(wordExampleHi(editing))}</textarea></div>
      <div class="field"><label>Synonym</label><input id="vocab-synonym" maxlength="200" value="${esc(editing?.synonym || '')}"></div>
      <div class="field"><label>Antonym</label><input id="vocab-antonym" maxlength="200" value="${esc(editing?.antonym || '')}"></div>
    </div>
    <div class="field"><label>One-line Memory Trick (yaad rakhne ki trick)</label><input id="vocab-trick" maxlength="300" value="${esc(editing?.trick || '')}"></div>
    <div class="form-grid">
      <div class="field">
        <label>PNG / JPG Image (max 5 MB, stored securely in DBByte)</label>
        <input id="vocab-image" type="file" accept=".png,.jpg,.jpeg,image/png,image/jpeg">
        ${editing && existKey && !state.vocabRemoveImage ? `<div class="preview-row">
          ${existImg ? `<img src="${esc(existImg)}" alt="Current">` : `<span class="muted">Image saved</span>`}
          <div style="flex:1"><small class="muted">${esc(editing.fileName || existKey)}</small></div>
          <button class="btn danger" type="button" data-action="vocab-remove-img">Remove</button>
        </div>` : ''}
      </div>
      <div class="field"><label>Picture Emoji (fallback when no image)</label><input id="vocab-emoji" maxlength="8" placeholder="📘" value="${esc(editing?.emoji || '📘')}"></div>
    </div>
    <div class="field">
      <label>Exam Tags (multi-select)</label>
      <div class="tag-checks">
        ${EXAM_TAGS.map(t => `<label class="tag-check"><input type="checkbox" class="vocab-tag-chk" value="${t}" ${selectedTags.includes(t) ? 'checked' : ''}><span>${t}</span></label>`).join('')}
      </div>
    </div>
    ${state.vocabUploadProgress !== null ? `<div class="upload-prog">Uploading image… ${state.vocabUploadProgress}%<div class="track"><i style="width:${state.vocabUploadProgress}%;background:linear-gradient(90deg,#4930C8,#6847FF)"></i></div></div>` : ''}
    ${state.vocabUploadError ? `<div class="upload-err">⚠️ ${esc(state.vocabUploadError)}</div>` : ''}
    <button class="btn" data-action="save-vocab">${editing ? 'Save Changes' : 'Publish Word'}</button>
  </section>

  <section class="card" style="grid-column:1 / -1">
    <div class="section-head" style="margin-top:0"><h3>📚 Manage Vocabulary Words</h3><span class="pill">${(state.vocab || []).length} words</span></div>
    ${wordRows || '<div class="empty">No vocabulary words published yet.</div>'}
  </section>

  <section class="card" style="grid-column:1 / -1">
    <h3>📝 Vocab Quiz Builder (JSON Import)</h3>
    <p>Paste a valid JSON array or quiz object. Every question needs <b>word</b>, question text, exactly 4 options and <b>correctOptionIndex</b> (0–3 or A–D).</p>
    <div class="field"><label>Quiz JSON</label><textarea id="vq-json-input" rows="10" placeholder='${esc(VOCAB_JSON_SAMPLE)}'></textarea></div>
    <div class="row" style="flex-wrap:wrap">
      <button class="btn" data-action="create-vocab-quiz-json">Publish Vocab Quiz (JSON)</button>
      <button class="btn secondary" data-action="vq-fill-sample">Fill Sample JSON</button>
    </div>
    ${state.vqJsonError ? `<div class="upload-err">⚠️ ${esc(state.vqJsonError)}</div>` : ''}
    <hr style="border:0;border-top:1px solid #E2DBFA;margin:20px 0">
    <h3>➕ Add Single Question Quiz (Quick Form)</h3>
    <div class="form-grid">
      <div class="field"><label>Quiz Title</label><input id="vqs-title" maxlength="140" placeholder="Quick Vocab Check"></div>
      <div class="field"><label>Word *</label><input id="vqs-word" maxlength="80" placeholder="Abundant"></div>
      <div class="field"><label>Question (English) *</label><input id="vqs-qen" maxlength="300" placeholder="Synonym of Abundant?"></div>
      <div class="field"><label>Question (Hindi)</label><input id="vqs-qhi" maxlength="300" placeholder="Abundant ka samanarthi?"></div>
      <div class="field"><label>Option A *</label><input id="vqs-o0" maxlength="160"></div>
      <div class="field"><label>Option B *</label><input id="vqs-o1" maxlength="160"></div>
      <div class="field"><label>Option C *</label><input id="vqs-o2" maxlength="160"></div>
      <div class="field"><label>Option D *</label><input id="vqs-o3" maxlength="160"></div>
      <div class="field"><label>Correct Option</label><select id="vqs-ans"><option value="0">A</option><option value="1">B</option><option value="2">C</option><option value="3">D</option></select></div>
      <div class="field"><label>Explanation (English / Hindi)</label><input id="vqs-exp" maxlength="400"></div>
    </div>
    <button class="btn secondary" data-action="create-vocab-quiz-single">Publish Single-Question Quiz</button>
    <div class="section-head"><h3>Manage Vocab Quizzes</h3><span class="pill">${(state.vocabQuizzes || []).length} quizzes</span></div>
    ${quizRows || '<div class="empty">No custom vocab quizzes published yet.</div>'}
  </section>`;
}

// ---------- Action Router ----------
export async function handleVocabAction(a, el, ctx) {
  const { state, fs, isAdmin, uploadToDbbyte, deleteDbbyteFile, toast, render, refresh } = ctx;
  const $ = s => document.querySelector(s);

  // Student Vocab Navigation
  if (a === 'vocab-date') { state.selectedVocabDate = el.dataset.date; state.vocabIndex = 0; render(); return true; }
  if (a === 'vocab-jump') { state.vocabIndex = Number(el.dataset.index) || 0; render(); return true; }
  if (a === 'vocab-prev') { state.vocabIndex = Math.max(0, (state.vocabIndex || 0) - 1); render(); return true; }
  if (a === 'vocab-next') {
    const { words } = getFilteredWords(state);
    if ((state.vocabIndex || 0) < words.length - 1) {
      state.vocabIndex = (state.vocabIndex || 0) + 1;
      render();
    } else if ((state.vocab || []).length >= 4) {
      const qs = words.slice(0, 10).map((w, i) => buildQuestionFromWord(w, state.vocab, i));
      startVocabQuizSession({ quizId: 'auto', title: 'Daily Auto Vocab Quiz', questions: qs, durationMinutes: Math.max(5, Math.ceil(qs.length * 0.75)) }, ctx, true);
    } else {
      toast('Admin needs at least 4 published words for Auto Quiz.');
    }
    return true;
  }

  // Starting Quizzes
  if (a === 'vocab-start-auto') {
    const all = state.vocab || [];
    if (all.length < 4) { toast('Need at least 4 published words.'); return true; }
    const pool = [...all].sort(() => Math.random() - 0.5).slice(0, 10);
    const qs = pool.map((w, i) => buildQuestionFromWord(w, all, i));
    startVocabQuizSession({ quizId: 'auto', title: 'Auto Vocab Quiz', questions: qs, durationMinutes: Math.max(5, Math.ceil(qs.length * 0.75)) }, ctx, true);
    return true;
  }
  if (a === 'vocab-start-quiz') {
    const qz = (state.vocabQuizzes || []).find(x => x.id === el.dataset.id);
    if (!qz) return true;
    startVocabQuizSession({
      quizId: qz.id,
      title: qz.title,
      questions: qz.questions || [],
      durationMinutes: qz.durationMinutes || 10,
      positiveMarks: qz.positiveMarks ?? 2,
      negativeMarks: qz.negativeMarks ?? 0.5,
    }, ctx, true);
    return true;
  }
  if (a === 'vocab-retry-weak' || a === 'vocab-retry-result-weak') {
    const source = a === 'vocab-retry-result-weak' ? (state.vocabQuizResult?.wrongWords || []) : (state.profile?.weakVocabWords || []);
    const keys = [...new Set(source.map(normWord).filter(Boolean))];
    const qs = keys.map(k => findQuestionForWeakWord(k, state)).filter(Boolean);
    if (!qs.length) { toast('No matching questions found for weak words.'); return true; }
    startVocabQuizSession({ quizId: 'retry_weak', title: 'Weak Words Retry Quiz', questions: qs, durationMinutes: Math.max(3, Math.ceil(qs.length * 0.75)) }, ctx, false);
    return true;
  }

  // Active Vocab Quiz Player Controls
  if (a === 'vq-toggle-lang') { if (state.activeVocabQuiz) { state.activeVocabQuiz.lang = state.activeVocabQuiz.lang === 'HINDI' ? 'ENGLISH' : 'HINDI'; render(); } return true; }
  if (a === 'vq-go') { if (state.activeVocabQuiz) { state.activeVocabQuiz.index = Number(el.dataset.index) || 0; render(); } return true; }
  if (a === 'vq-prev') { if (state.activeVocabQuiz) { state.activeVocabQuiz.index = Math.max(0, state.activeVocabQuiz.index - 1); render(); } return true; }
  if (a === 'vq-save-next') {
    const s = state.activeVocabQuiz;
    if (s) { s.index = Math.min(s.questions.length - 1, s.index + 1); render(); }
    return true;
  }
  if (a === 'vq-mark-next') {
    const s = state.activeVocabQuiz;
    if (s) {
      s.marked[s.questions[s.index].id] = 1;
      s.index = Math.min(s.questions.length - 1, s.index + 1);
      render();
    }
    return true;
  }
  if (a === 'vq-clear') {
    const s = state.activeVocabQuiz;
    if (s) {
      const qid = s.questions[s.index].id;
      delete s.answers[qid];
      delete s.marked[qid];
      render();
    }
    return true;
  }
  if (a === 'vq-submit') {
    if (state.activeVocabQuiz && confirm('Submit this vocab quiz now?')) {
      await submitVocabQuiz(false, ctx);
    }
    return true;
  }
  if (a === 'vq-close-result') { state.vocabQuizResult = null; render(); return true; }

  // Web Push Prompt Actions
  if (a === 'enable-push') { await requestWebPushPermission(ctx); return true; }
  if (a === 'dismiss-push') { state.pushPromptDismissed = true; render(); return true; }

  // Admin Vocab CRUD
  if (a === 'edit-vocab') {
    if (!isAdmin()) return true;
    state.editingVocabId = el.dataset.id;
    state.vocabRemoveImage = false;
    state.vocabUploadError = '';
    state.vocabUploadProgress = null;
    render();
    window.scrollTo(0, 0);
    return true;
  }
  if (a === 'cancel-edit-vocab') {
    state.editingVocabId = null;
    state.vocabRemoveImage = false;
    state.vocabUploadError = '';
    state.vocabUploadProgress = null;
    render();
    return true;
  }
  if (a === 'vocab-remove-img') {
    state.vocabRemoveImage = true;
    render();
    return true;
  }
  if (a === 'save-vocab') {
    if (!isAdmin()) return true;
    state.vocabUploadError = '';
    const word = $('#vocab-word')?.value.trim() || '';
    const meaningEn = $('#vocab-meaning-en')?.value.trim() || '';
    const meaningHi = $('#vocab-meaning-hi')?.value.trim() || '';
    const exampleEn = $('#vocab-example-en')?.value.trim() || '';
    const exampleHi = $('#vocab-example-hi')?.value.trim() || '';
    const synonym = $('#vocab-synonym')?.value.trim() || '';
    const antonym = $('#vocab-antonym')?.value.trim() || '';
    const trick = $('#vocab-trick')?.value.trim() || '';
    const emoji = $('#vocab-emoji')?.value.trim() || '📘';
    const publishDate = $('#vocab-date')?.value.trim() || todayDateIso();
    const examTags = [...document.querySelectorAll('.vocab-tag-chk:checked')].map(c => c.value);
    const file = $('#vocab-image')?.files?.[0] || null;

    if (!word || (!meaningEn && !meaningHi) || (!exampleEn && !exampleHi)) {
      state.vocabUploadError = 'Word, meaning and example sentence are required.';
      render();
      return true;
    }

    const editing = state.editingVocabId ? (state.vocab || []).find(w => w.id === state.editingVocabId) : null;
    let objectKey = editing ? wordImageKey(editing) : '';
    let fileName = editing?.fileName || '';
    let fileType = editing?.fileType || '';
    let fileSize = editing?.fileSize || 0;
    const oldKeyToDelete = (editing && (file || state.vocabRemoveImage)) ? objectKey : '';

    if (state.vocabRemoveImage && !file) {
      objectKey = ''; fileName = ''; fileType = ''; fileSize = 0;
    }

    if (file) {
      const okType = ['image/png', 'image/jpeg'].includes(file.type);
      const okExt = /\.(png|jpe?g)$/i.test(file.name);
      if (!okType || !okExt) {
        state.vocabUploadError = 'Only PNG or JPG/JPEG images are allowed.';
        render();
        return true;
      }
      if (file.size > MAX_VOCAB_IMAGE_BYTES) {
        state.vocabUploadError = `Image must be 5 MB or smaller (selected: ${(file.size / 1024 / 1024).toFixed(2)} MB).`;
        render();
        return true;
      }
      try {
        state.vocabUploadProgress = 0;
        render();
        const prefixedFile = new File([file], `vocab-${file.name.replace(/[^A-Za-z0-9._-]/g, '_')}`, { type: file.type });
        // Use 'materials' category so upload works immediately on existing deployed Cloudflare Worker too
        objectKey = await uploadToDbbyte(prefixedFile, 'materials', pct => {
          state.vocabUploadProgress = pct;
          const box = document.querySelector('.upload-prog');
          if (box) {
            box.innerHTML = `Uploading image… ${pct}%<div class="track"><i style="width:${pct}%;background:linear-gradient(90deg,#4930C8,#6847FF)"></i></div>`;
          }
        });
        fileName = file.name;
        fileType = file.type === 'image/png' ? 'PNG' : 'JPG';
        fileSize = file.size;
      } catch (e) {
        state.vocabUploadProgress = null;
        state.vocabUploadError = 'Image upload failed: ' + (e.message || 'Check DBByte Worker & CORS.');
        render();
        return true;
      }
    }

    const payload = {
      word,
      meaning: meaningEn || meaningHi,
      meaningEn: meaningEn || meaningHi,
      meaningHi,
      example: exampleEn || exampleHi,
      exampleEn: exampleEn || exampleHi,
      exampleHi,
      synonym,
      antonym,
      trick,
      emoji,
      examTags,
      publishDate,
      objectKey,
      storagePath: objectKey,
      fileName,
      fileType,
      fileSize,
      published: true,
      updatedAt: fs.serverTimestamp(),
    };

    if (editing) {
      await fs.updateDoc(fs.doc(fs.db, 'vocabWords', editing.id), payload);
      if (oldKeyToDelete && oldKeyToDelete !== objectKey) await deleteDbbyteFile(oldKeyToDelete);
      toast('Vocabulary word updated!');
    } else {
      await fs.addDoc(fs.collection(fs.db, 'vocabWords'), { ...payload, createdAt: fs.serverTimestamp() });
      toast('Vocabulary word published!');
    }

    state.editingVocabId = null;
    state.vocabRemoveImage = false;
    state.vocabUploadProgress = null;
    state.vocabUploadError = '';
    await refresh();
    return true;
  }
  if (a === 'delete-vocab') {
    if (!isAdmin() || !confirm('Delete this vocabulary word and its image permanently?')) return true;
    const w = (state.vocab || []).find(x => x.id === el.dataset.id);
    if (w) await deleteDbbyteFile(wordImageKey(w));
    await fs.deleteDoc(fs.doc(fs.db, 'vocabWords', el.dataset.id));
    if (state.editingVocabId === el.dataset.id) state.editingVocabId = null;
    toast('Vocabulary word deleted.');
    await refresh();
    return true;
  }

  // Admin Quiz Builder
  if (a === 'vq-fill-sample') {
    const box = $('#vq-json-input');
    if (box) box.value = VOCAB_JSON_SAMPLE;
    state.vqJsonError = '';
    return true;
  }
  if (a === 'create-vocab-quiz-json') {
    if (!isAdmin()) return true;
    state.vqJsonError = '';
    try {
      const parsed = parseVocabQuizJson($('#vq-json-input')?.value || '', 'Vocab Quiz ' + todayDateIso());
      await fs.addDoc(fs.collection(fs.db, 'vocabQuizzes'), {
        ...parsed,
        createdBy: state.user.uid,
        createdAt: fs.serverTimestamp(),
        updatedAt: fs.serverTimestamp(),
      });
      toast(`Vocab quiz published (${parsed.questions.length} Q)!`);
      await refresh();
    } catch (e) {
      state.vqJsonError = e.message || 'Invalid JSON';
      render();
    }
    return true;
  }
  if (a === 'create-vocab-quiz-single') {
    if (!isAdmin()) return true;
    const title = $('#vqs-title')?.value.trim() || 'Quick Vocab Quiz';
    const word = $('#vqs-word')?.value.trim() || '';
    const textEn = $('#vqs-qen')?.value.trim() || '';
    const textHi = $('#vqs-qhi')?.value.trim() || '';
    const opts = [0, 1, 2, 3].map(i => $('#vqs-o' + i)?.value.trim() || '');
    const ans = Number($('#vqs-ans')?.value || 0);
    const exp = $('#vqs-exp')?.value.trim() || '';
    if (!word || (!textEn && !textHi) || opts.some(o => !o)) {
      toast('Word, question text and all 4 options are required.');
      return true;
    }
    await fs.addDoc(fs.collection(fs.db, 'vocabQuizzes'), {
      title,
      durationMinutes: 5,
      positiveMarks: 2,
      negativeMarks: 0.5,
      publishDate: todayDateIso(),
      published: true,
      questions: [{
        id: 'vq_1',
        word,
        textEn: textEn || textHi,
        textHi: textHi || textEn,
        optionsEn: opts,
        optionsHi: opts,
        correctOptionIndex: ans,
        explanationEn: exp,
        explanationHi: exp,
      }],
      createdBy: state.user.uid,
      createdAt: fs.serverTimestamp(),
      updatedAt: fs.serverTimestamp(),
    });
    toast('Single-question vocab quiz published!');
    await refresh();
    return true;
  }
  if (a === 'delete-vocab-quiz') {
    if (!isAdmin() || !confirm('Delete this vocab quiz?')) return true;
    await fs.deleteDoc(fs.doc(fs.db, 'vocabQuizzes', el.dataset.id));
    toast('Vocab quiz deleted.');
    await refresh();
    return true;
  }

  return false;
}
