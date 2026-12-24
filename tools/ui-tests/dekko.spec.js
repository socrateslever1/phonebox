// Dekko layer: standby page while the computer is locked, pill notices, meeting pill.
// The demo state is driven through the same applyState the agent stream uses.
const { test, expect } = require('@playwright/test');

async function open(page) {
  await page.addInitScript((config) => localStorage.setItem('pb-demo-config', config), JSON.stringify({
    night: { enabled: false }, rules: [], shortcuts: [],
    display: { standbyOnLock: true, meetingPill: true },
    pages: [{ id: 'home', title: 'Home', widgets: [{ id: 'c', type: 'clock', x: 0, y: 0, w: 12, h: 6 }] }],
  }));
  await page.goto('/panel/');
  await expect(page.locator('[data-id="home"] .w-clock')).toBeVisible();
}

test('locking the computer shows standby, unlocking returns to the page', async ({ page }) => {
  await open(page);
  await page.evaluate(async () => {
    const main = await import('/panel/main.js');
    main.applyState({ ts: Date.now(), locked: true, media: { title: 'Song', artist: 'Artist' } });
  });
  await expect(page.locator('#standby')).toBeVisible();
  await expect(page.locator('#standby .sb-clock')).toHaveText(/\d{2}:\d{2}/);
  await expect(page.locator('#standby .sb-bars')).toContainText('Day');
  await page.evaluate(async () => {
    const main = await import('/panel/main.js');
    main.applyState({ ts: Date.now() + 1000, locked: false });
  });
  await expect(page.locator('#standby')).toHaveCount(0);
  await expect(page.locator('[data-id="home"] .w-clock')).toBeVisible();
});

test('notices are pills: tap expands, tap again dismisses', async ({ page }) => {
  await open(page);
  await page.evaluate(async () => {
    const main = await import('/panel/main.js');
    main.toast('Session finished', 'ok', '', 30);
  });
  const pill = page.locator('#toast.pill.on');
  await expect(pill).toBeVisible();
  await pill.click();
  await expect(pill).toHaveClass(/open/);
  await pill.click();
  await expect(page.locator('#toast')).not.toHaveClass(/on/);
});
