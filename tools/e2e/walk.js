const { chromium } = require('playwright-core');
const base = process.argv[2] || 'http://localhost:8080/';
(async () => {
  const browser = await chromium.launch({ executablePath: process.env.CHROME_PATH });
  const page = await browser.newPage({ viewport: { width: 390, height: 844 }, deviceScaleFactor: 2, timezoneId: 'America/Los_Angeles' });
  const errors = [];
  page.on('pageerror', (e) => errors.push('pageerror: ' + e.message));
  page.on('console', (m) => { if (m.type() === 'error') errors.push('console: ' + m.text()); });
  let n = 0;
  const shot = async (name) => { await page.waitForTimeout(150); await page.screenshot({ path: `shots/${String(++n).padStart(2, '0')}-${name}.png` }); };
  const click = async (sel) => { await page.locator(sel).first().click(); await page.waitForTimeout(120); };
  const text = async () => page.locator('#phone').innerText();
  const expect = async (s, why) => { const t = await text(); if (!t.includes(s)) { await shot('FAIL'); throw new Error(`Expected "${s}" (${why}). Screen:\n${t.slice(0, 900)}`); } };
  const toast = async () => (await page.locator('.toast').count()) ? page.locator('.toast').innerText() : '';
  const hhmm = (minsAgo) => { const d = new Date(Date.now() - minsAgo * 60000); return `${String(d.getHours()).padStart(2, '0')}:${String(d.getMinutes()).padStart(2, '0')}`; };

  await page.goto(base);
  await click('#roles .acct');
  await click('[data-a="resetDemo"]'); await click('[data-a="doReset"]');
  await shot('login');
  await click('[data-a="login"][data-v="1"]');
  await expect('Hi, Maria', 'parent home');
  await expect('Whoops Report needs your signature', 'seeded unsigned report');
  await shot('parent-home');

  // morning log: validation, then save
  await click('[data-a="go"][data-v="p_morning"]');
  await click('[data-a="saveMorning"]');
  await expect('Add the time Mia woke up', 'server-side field error');
  await page.fill('#wake', hhmm(2));
  await click('[data-a="setf"][data-v="Toast"]');
  await click('[data-a="saveMorning"]');
  await expect('Woke', 'morning log saved');

  // medication: consent required, then signed
  await click('[data-a="go"][data-v="p_meds"]');
  await page.fill('[data-f="name"]', "Children's Zyrtec");
  await page.fill('[data-f="dose"]', '2.5 mL');
  await click('[data-a="toggleTime"][data-v="9:00 AM"]');
  await page.fill('[data-f="reason"]', 'Hay fever');
  await click('[data-a="saveMed"]');
  await expect('Medication consent', 'consent modal');
  await page.fill('#signName', 'Maria');
  await click('[data-a="signConsent"]');
  await expect('Type your first and last name', 'signature rule');
  await page.fill('#signName', 'Maria Lopez');
  await click('[data-a="signConsent"]');
  await expect('Hand to teacher at drop-off', 'med saved with status');
  await shot('parent-meds');
  await click('[data-a="back"]');

  // check in with PIN: wrong then right
  await click('[data-a="go"][data-v="p_checkin"]');
  await click('[data-a="ciMode"][data-v="pin"]');
  for (let i = 0; i < 4; i++) await page.fill(`[data-pin="${i}"]`, '1');
  await click('[data-a="ciPin"]');
  await expect('2 tries left', 'PIN tries enforced by service');
  for (let i = 0; i < 4; i++) await page.fill(`[data-pin="${i}"]`, '2468'[i]);
  await click('[data-a="ciPin"]');
  await expect('Waiting for Ms. Rivera to confirm', 'pending check-in');
  await shot('parent-checked-in');

  // teacher confirms, accepts med, records dose, logs a meal
  await click('#roles [data-v="teacher"]');
  await expect('Mia Lopez is arriving', 'arrival card');
  await expect('Woke', 'morning log visible to teacher');
  await shot('teacher-arrival');
  await click('[data-a="receive"][data-v="1"]');
  await expect('Mia is checked in', 'toast');
  await click('[data-a="tab"][data-v="t_meds"]');
  await click('[data-a="medCheck"][data-v$=":a"]'); await click('[data-a="medCheck"][data-v$=":b"]'); await click('[data-a="medCheck"][data-v$=":c"]');
  await click('[data-a="medAccept"]');
  await expect('Record dose', 'dose scheduled');
  await click('[data-a="doseOpen"]');
  await page.fill('#dTime', hhmm(1));
  await click('[data-a="doDose"]');
  await expect('Given', 'dose recorded');
  await click('[data-a="doseOpen"]');
  await expect('Dose already given', 'double-dose guard');
  await click('.sheet [data-a="closeModal"]');
  await shot('teacher-meds');
  await click('[data-a="tab"][data-v="t_log"]');
  await click('[data-a="lgType"][data-v="meal"]');
  await click('[data-a="lgSel"][data-v="1"]');
  await click('[data-a="setf"][data-v="Most"]');
  await click('[data-a="saveLog"]');
  if (!(await toast()).includes('Saved for 1 child')) throw new Error('meal not saved: ' + (await toast()));
  // photo consent block
  await click('[data-a="tab"][data-v="t_more"]');
  await click('[data-a="go"][data-v="t_photo"]');
  await click('[data-a="tag"][data-v="5"]');
  await expect("Can't share: no photo consent", 'consent block');
  await shot('teacher-photo-blocked');
  await click('[data-a="cropOut"]'); await click('[data-a="tag"][data-v="1"]');
  await click('[data-a="sharePhoto"]');

  // parent: timeline, sign incident, pick-up with first-time person
  await click('#roles [data-v="parent"]');
  await click('[data-a="tab"][data-v="p_timeline"]');
  await expect('Lunch: ate most', 'meal in timeline');
  await expect("Children's Zyrtec given", 'dose in timeline');
  await expect('New photo', 'photo in timeline');
  await shot('parent-timeline');
  await click('[data-a="tab"][data-v="p_home"]');
  await click('[data-a="go"][data-v="p_checkout"]');
  await click('[data-a="coPerson"][data-v="c:1"]');
  await click('[data-a="coNext"]');
  await click('[data-a="coVerify"]');
  await expect('Sign Whoops Report', 'unsigned report blocks hand-over');
  await shot('parent-checklist-blocked');
  await click('[data-a="go"][data-v^="p_incident"]');
  await click('[data-a="signIncident"]');
  await page.fill('#signName', 'Maria Lopez');
  await click('[data-a="doSignIncident"]');
  await expect('Incident reports signed', 'back on checklist');
  await click('[data-a="coRequest"]');
  await expect('show your photo ID', 'first-time pick-up needs ID');

  // teacher verifies ID and hands over
  await click('#roles [data-v="teacher"]');
  await click('[data-a="tab"][data-v="t_pickup"]');
  await expect('First pick-up: check photo ID', 'ID check');
  await shot('teacher-id-check');
  await click('[data-a="idYes"]');
  await click('[data-a="handItem"]');
  await click('[data-a="handover"]'); await click('[data-a="doHandover"]');
  await expect('No pick-ups waiting', 'hand-over done');

  await click('#roles [data-v="parent"]');
  await expect('Checked out at', 'parent sees confirmation');
  await click('[data-a="go"][data-v="p_home"]');
  await expect('Mia is home', 'checked out');
  await shot('parent-home-done');

  // director: injury alert close rules, billing, reports, demo clock
  await click('#roles [data-v="director"]');
  await expect('Serious injury: Leo Park', 'seeded alert');
  await click('[data-a="injCall"][data-v$="|Reached"]');
  await page.fill('[data-alert]', await page.evaluate(() => ISO_TODAY)); await page.locator('[data-alert]').dispatchEvent('change');
  await page.waitForTimeout(150);
  await click('[data-a="resolve"]');
  await expect('Closed at', 'alert closed');
  await shot('director-alerts');
  await click('[data-a="tab"][data-v="d_billing"]');
  await click('[data-a="payOpen"][data-v="4"]');
  await page.fill('#pAmt', '9999'); await click('[data-a="doRecord"]');
  if (!(await toast()).includes('more than the balance')) throw new Error('overpay not refused: ' + (await toast()));
  await click('[data-a="payOpen"][data-v="4"]'); await click('[data-a="doRecord"]');
  await shot('director-billing');
  await click('[data-a="tab"][data-v="d_records"]');
  await click('[data-a="rec"][data-v="Reports"]');
  await expect('Mia Lopez', 'attendance report from DB');
  await shot('director-reports');
  await click('[data-a="rec"][data-v="Demo"]');
  await click('[data-a="clockJump"][data-v="grace"]');
  await click('#roles [data-v="parent"]');
  await expect('tuition is overdue', 'late fee after grace period');
  await shot('parent-overdue');
  await click('[data-a="go"][data-v="p_tuition"]');
  await expect('$25.00', 'late fee line');
  await click('[data-a="payTuition"]'); await click('[data-a="doPay"]');
  await expect('Receipt sent', 'paid');
  await click('#roles [data-v="director"]');
  await click('[data-a="tab"][data-v="d_records"]'); await click('[data-a="rec"][data-v="Demo"]');
  await click('[data-a="clockJump"][data-v="0"]');
  await click('[data-a="rec"][data-v="Access"]');
  await shot('director-access');

  // blocked pick-up: a fresh day, Mia checked in, David (court order) tries
  await click('[data-a="rec"][data-v="Demo"]'); await click('[data-a="resetDemo"]'); await click('[data-a="doReset"]');
  await click('#roles [data-v="parent"]');
  await click('[data-a="go"][data-v="p_checkin"]'); await click('[data-a="ciScan"][data-v="ok"]'); await click('[data-a="skipLog"]');
  await click('#roles [data-v="teacher"]'); await click('[data-a="receive"][data-v="1"]');
  await click('#roles [data-v="parent"]'); await click('[data-a="tab"][data-v="p_home"]');
  await click('[data-a="go"][data-v="p_checkout"]'); await click('[data-a="coPerson"][data-v="g:3"]'); await click('[data-a="coNext"]');
  await expect('Check-out not allowed', 'court order block');
  await shot('parent-blocked');
  await click('#roles [data-v="director"]');
  await expect('Unauthorized pick-up attempt', 'director alerted');
  await shot('director-pickup-alert');
  await expect('Call Maria Lopez', "pick-up alert calls the child's own parent");
  // Leo Park's serious injury: no answer -> the Park family's other contacts, never another family's
  await click('[data-a="injCall"][data-v$="|No answer"]');
  await expect('Ken Park', "injury alert lists the Park family's contacts");
  if ((await text()).includes('Rosa Lopez')) throw new Error("another family's contact shown on Leo's alert");
  await shot('director-injury-call-list');

  // Butterflies teacher: only Leo Park, and More > Flag supplies works (used to crash on Mia's data)
  await click('#roles .acct');
  await click('[data-a="login"][data-v="5"]');
  await expect('Leo', 'Butterflies class list');
  if ((await page.locator('#body').innerText()).includes('Mia')) throw new Error('Sunflowers child shown to the Butterflies teacher');
  await click('[data-a="tab"][data-v="t_more"]');
  await click('[data-a="go"][data-v="t_supply"]');
  await expect('For Leo', 'supply flags are for a child in his room');
  await click('[data-a="flag"][data-v="bring:Wipes"]');
  await expect('Wipes', 'flag saved');
  await shot('hale-supplies');

  console.log('E2E OK, screenshots:', n);
  if (errors.length) { console.log('JS errors:\n' + errors.join('\n')); process.exitCode = 1; }
  await browser.close();
})().catch((e) => { console.error(e.message); process.exit(1); });
